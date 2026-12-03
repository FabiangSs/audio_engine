#ifndef AE_MAXXBASS_PROCESSOR_H
#define AE_MAXXBASS_PROCESSOR_H

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>

namespace ae {

// Independent psychoacoustic bass enhancer inspired by public technical
// descriptions. This is an original implementation, not Waves source code.
class MaxxBassProcessor {
public:
    struct Params {
        float crossoverHz = 78.0f;
        float originalDb = 0.0f;
        float harmonicsDb = -19.04f;
        float decayDb = -13.89f;
        float ratio = 1.47f;
        float responseMs = 17.0f;
        int harmonicsHpfMode = 1; // 0 wideband, 1 12 dB, 2 24 dB, 3 elliptic approximation
        float subProtectHz = 56.0f;
        float outputDb = 0.0f;
        bool enabled = false;
    };

    void configure(const Params& p, int sampleRate, int channels, int bytesPerSample, bool isFloat) {
        params_ = p;
        sampleRate_ = std::max(8000, sampleRate);
        channels_ = std::max(1, channels);
        bytesPerSample_ = bytesPerSample;
        isFloat_ = isFloat;
        update();
        reset();
    }

    void setParams(const Params& p) {
        params_ = p;
        update();
        reset();
    }

    void reset() {
        for (int c = 0; c < 2; ++c) {
            lp1_[c].reset(); lp2_[c].reset();
            hp1_[c].reset(); hp2_[c].reset();
            protect_[c].reset(); feedbackHp_[c].reset();
            wideHp_[c].reset(); harmHp1_[c].reset(); harmHp2_[c].reset();
            elliptic1_[c].reset(); elliptic2_[c].reset();
            env_[c] = feedback_[c] = previousLf_[c] = 0.0;
        }
        linkedEnv_ = 0.0;
    }

    bool enabled() const { return params_.enabled; }

    void process(uint8_t* data, int bytes) {
        if (!params_.enabled || !data || bytesPerSample_ < 2 || channels_ < 1 || channels_ > 2) return;
        const int frameBytes = bytesPerSample_ * channels_;
        if (frameBytes <= 0) return;
        const int frames = bytes / frameBytes;
        for (int i = 0; i < frames; ++i) {
            double in[2] = {0.0, 0.0};
            double base[2] = {0.0, 0.0};
            double harmonic[2] = {0.0, 0.0};
            for (int c = 0; c < channels_; ++c) {
                uint8_t* ptr = data + i * frameBytes + c * bytesPerSample_;
                in[c] = readSample(ptr);
                const double lf = lp2_[c].process(lp1_[c].process(in[c]));
                const double hf = hp2_[c].process(hp1_[c].process(in[c]));

                const double mid = 0.5 * (previousLf_[c] + lf);
                previousLf_[c] = lf;
                double fb = feedbackHp_[c].process(mid * feedback_[c]) * decayGain_;
                if (std::abs(fb) > 3.5) fb = 4.0 * std::tanh(fb * 0.25);
                const double stage1 = mid + fb;
                feedback_[c] = stage1;

                fb = feedbackHp_[c].process(lf * feedback_[c]) * decayGain_;
                if (std::abs(fb) > 3.5) fb = 4.0 * std::tanh(fb * 0.25);
                const double stage2 = lf + fb;
                feedback_[c] = stage2;
                const double raw = 0.5 * (stage1 + stage2);

                double harm = raw;
                if (params_.harmonicsHpfMode == 0) harm = wideHp_[c].process(raw);
                else if (params_.harmonicsHpfMode == 1) harm = harmHp1_[c].process(raw);
                else if (params_.harmonicsHpfMode == 2) harm = harmHp2_[c].process(harmHp1_[c].process(raw));
                else harm = elliptic2_[c].process(elliptic1_[c].process(raw)) * 0.94406088;

                base[c] = protect_[c].process(hf + lf * originalGain_);
                harmonic[c] = harm;
            }

            double energy = 0.0;
            for (int c = 0; c < channels_; ++c) energy += harmonic[c] * harmonic[c];
            energy /= channels_;
            const double coeff = energy > linkedEnv_ ? attack_ : release_;
            linkedEnv_ += coeff * (energy - linkedEnv_);
            const double gate = linkedEnv_ / (linkedEnv_ + 1.0e-9);
            const double comp = std::min(16.0, std::max(0.25,
                std::pow((linkedEnv_ + 1.0e-9) / 0.001, exponent_)));
            const double compGain = 1.0 + gate * (comp - 1.0);

            for (int c = 0; c < channels_; ++c) {
                double y = (base[c] + harmonic[c] * compGain * harmonicGain_) * outputGain_;
                const double a = std::abs(y);
                if (a > 0.90) y = (y < 0.0 ? -1.0 : 1.0) *
                    (0.90 + 0.10 * std::tanh((a - 0.90) / 0.10));
                writeSample(data + i * frameBytes + c * bytesPerSample_, y);
            }
        }
    }

private:
    struct Biquad {
        double b0=1, b1=0, b2=0, a1=0, a2=0, x1=0, x2=0, y1=0, y2=0;
        void reset() { x1=x2=y1=y2=0; }
        void set(double nb0,double nb1,double nb2,double na1,double na2) {
            b0=nb0; b1=nb1; b2=nb2; a1=na1; a2=na2; reset();
        }
        double process(double x) {
            double y=b0*x+b1*x1+b2*x2-a1*y1-a2*y2;
            if (std::abs(y)<1.0e-18) y=0;
            x2=x1; x1=x; y2=y1; y1=y;
            return y;
        }
    };

    static double clamp(double x,double lo,double hi) { return std::max(lo,std::min(hi,x)); }
    static double db(double v) { return std::pow(10.0,v/20.0); }

    void lowpass(Biquad& q,double fc,double sr) {
        const double w=std::tan(3.14159265358979323846*fc/sr), w2=w*w;
        const double a0=1.0+1.4142135623730951*w+w2;
        const double b0=w2/a0;
        q.set(b0,2*b0,b0,2*(w2-1)/a0,(1-1.4142135623730951*w+w2)/a0);
    }
    void highpass(Biquad& q,double fc,double sr) {
        const double w=std::tan(3.14159265358979323846*fc/sr), w2=w*w;
        const double a0=1.0+1.4142135623730951*w+w2;
        const double b0=1.0/a0;
        q.set(b0,-2*b0,b0,2*(w2-1)/a0,(1-1.4142135623730951*w+w2)/a0);
    }
    void setElliptic(Biquad& q, double wz, double pr, double piP, double W) {\n        const double wz2 = (wz * W) * (wz * W);\n        const double wp2 = (pr * pr + piP * piP) * (W * W);\n        const double aPr = -2.0 * pr * W;\n        const double a0 = 1.0 + aPr + wp2;\n        const double b0 = (1.0 + wz2) / a0;\n        q.set(b0, 2.0 * (wz2 - 1.0) / a0, b0,\n              2.0 * (wp2 - 1.0) / a0, (1.0 - aPr + wp2) / a0);\n    }\n    void update() {
        const double sr=sampleRate_;
        const double fc=clamp(params_.crossoverHz,30.0,sr*0.4);
        const double protectHz=clamp(params_.subProtectHz,12.0,fc*1.5);
        const double feedbackHz=std::max(25.0,fc*0.75);
        for(int c=0;c<2;++c) {
            lowpass(lp1_[c],fc,sr); lowpass(lp2_[c],fc,sr);
            highpass(hp1_[c],fc,sr); highpass(hp2_[c],fc,sr);
            highpass(protect_[c],protectHz,sr);
            highpass(feedbackHp_[c],feedbackHz,sr*2.0);
            highpass(wideHp_[c],18.0,sr);
            highpass(harmHp1_[c],fc,sr);
            highpass(harmHp2_[c],fc,sr);
            const double W = std::tan(3.14159265358979323846*fc/sr);
            setElliptic(elliptic1_[c],0.25897476,-1.01287891,1.09882039,W);
            setElliptic(elliptic2_[c],0.57648071,-0.12809689,0.96216739,W);
        }
        originalGain_=params_.originalDb<=-47.5f?0.0:db(params_.originalDb);
        harmonicGain_=params_.harmonicsDb<=-47.5f?0.0:db(params_.harmonicsDb);
        outputGain_=db(params_.outputDb);
        decayGain_=db(params_.decayDb)*1.4;
        const double ratio=clamp(params_.ratio,1.0,4.0);
        exponent_=(0.25/ratio)-0.5;
        attack_=1.0-std::exp(-1.0/(sr*0.002));
        release_=1.0-std::exp(-1.0/(sr*(std::max(10.0f,params_.responseMs)*0.001)));

    }
    double readSample(const uint8_t* p) const {
        if(isFloat_ && bytesPerSample_==4) { float v; std::memcpy(&v,p,4); return std::isfinite(v)?clamp(v,-1.0,1.0):0.0; }
        if(bytesPerSample_==2) { int16_t v; std::memcpy(&v,p,2); return v/32768.0; }
        if(bytesPerSample_==4) { int32_t v; std::memcpy(&v,p,4); return v/2147483648.0; }
        if(bytesPerSample_==3) { int32_t v=(int32_t)(p[0]|(p[1]<<8)|(p[2]<<16)); if(v&0x800000)v|=~0xffffff; return v/8388608.0; }
        return 0.0;
    }
    void writeSample(uint8_t* p,double x) const {
        x=clamp(x,-1.0,0.999999999);
        if(isFloat_ && bytesPerSample_==4) { float v=(float)x; std::memcpy(p,&v,4); return; }
        if(bytesPerSample_==2) { int16_t v=(int16_t)std::lrint(x*32767.0); std::memcpy(p,&v,2); return; }
        if(bytesPerSample_==4) { int32_t v=(int32_t)std::llrint(x*2147483647.0); std::memcpy(p,&v,4); return; }
        if(bytesPerSample_==3) { int32_t v=(int32_t)std::llrint(x*8388607.0); p[0]=(uint8_t)v; p[1]=(uint8_t)(v>>8); p[2]=(uint8_t)(v>>16); }
    }

    Params params_{};
    int sampleRate_=48000, channels_=2, bytesPerSample_=4;
    bool isFloat_=false;
    Biquad lp1_[2],lp2_[2],hp1_[2],hp2_[2],protect_[2],feedbackHp_[2];
    Biquad wideHp_[2],harmHp1_[2],harmHp2_[2],elliptic1_[2],elliptic2_[2];
    double feedback_[2]{},previousLf_[2]{},env_[2]{},linkedEnv_=0;
    double originalGain_=1,harmonicGain_=0.1,outputGain_=1,decayGain_=0.2;
    double exponent_=-0.33,attack_=0.1,release_=0.01;
};
} // namespace ae
#endif

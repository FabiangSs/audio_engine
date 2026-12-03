package com.ourplayer;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.content.SharedPreferences;
import java.util.Locale;

public class FxActivity extends Activity {
    private static final String PREFS = "maxxbass_fx";
    private static final String[] KEYS = {"crossover","original","harmonics","decay","ratio","response","mode","protect","output"};
    private static final String[] NAMES = {"Crossover","Original bass","Harmonics level","Decay","Upward ratio","Response","Harmonics HPF","Sub protection","Output trim"};
    private static final String[] UNITS = {"Hz","dB","dB","dB","x","ms","","Hz","dB"};
    private static final float[] MIN = {40,-48,-48,-24,1,10,0,16,-12};
    private static final float[] MAX = {256,6,12,-6,4,30,3,120,6};
    private static final float[] STEP = {1,.5f,.5f,.5f,.05f,1,1,1,.5f};
    private static final float[] DEFAULTS = {78,0,-19.04f,-13.89f,1.47f,17,1,56,0};
    private final float[] values = new float[9];
    private Switch active;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        for (int i=0;i<9;i++) values[i]=p.getFloat(KEYS[i],DEFAULTS[i]);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(18),dp(20),dp(16));
        root.setBackgroundColor(Color.rgb(12,16,23));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);
        Button back = button("‹");
        back.setTextSize(25);
        top.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        back.setOnClickListener(v -> finish());
        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        TextView title = text("VIRTUAL BASS",22,true,Color.WHITE);
        TextView sub = text("MAXXBASS · DSP MODULE",10,false,Color.rgb(145,160,180));
        heading.addView(title); heading.addView(sub);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(0,-2,1);
        hp.leftMargin=dp(12); top.addView(heading,hp);
        root.addView(top);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(16),dp(16),dp(16),dp(16));
        GradientDrawable card = new GradientDrawable();
        card.setColor(Color.rgb(24,32,45)); card.setCornerRadius(dp(18));
        hero.setBackground(card);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1,-2);
        cp.topMargin=dp(18); root.addView(hero,cp);
        active = new Switch(this);
        active.setText("Procesamiento activo");
        active.setTextColor(Color.WHITE);
        active.setChecked(p.getBoolean("enabled",false));
        hero.addView(active);
        status = text("Generación armónica · crossover · control dinámico",11,false,Color.rgb(155,174,196));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1,-2);
        sp.topMargin=dp(8); hero.addView(status,sp);

        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        String[] presetNames={"Neutro","Bafle PA","Compacto"};
        for(int k=0;k<3;k++) {
            final int id=k;
            Button b=button(presetNames[k]);
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(44),1);
            bp.rightMargin=dp(5); bp.topMargin=dp(14);
            presets.addView(b,bp);
            b.setOnClickListener(v -> applyPreset(id));
        }
        root.addView(presets);

        ScrollView scroll=new ScrollView(this);
        LinearLayout sliders=new LinearLayout(this);
        sliders.setOrientation(LinearLayout.VERTICAL);
        for(int i=0;i<9;i++) addSlider(sliders,i);
        scroll.addView(sliders);
        LinearLayout.LayoutParams scp=new LinearLayout.LayoutParams(-1,0,1);
        scp.topMargin=dp(12); root.addView(scroll,scp);

        LinearLayout footer=new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        Button reset=button("Restablecer");
        Button apply=button("GUARDAR Y APLICAR");
        footer.addView(reset,new LinearLayout.LayoutParams(0,dp(52),1));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(52),2);
        ap.leftMargin=dp(8); footer.addView(apply,ap);
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);
        fp.topMargin=dp(10); root.addView(footer,fp);
        reset.setOnClickListener(v -> { System.arraycopy(DEFAULTS,0,values,0,9); rebuildSliders(); });
        apply.setOnClickListener(v -> {
            SharedPreferences.Editor e=getSharedPreferences(PREFS,MODE_PRIVATE).edit();
            for(int i=0;i<9;i++) e.putFloat(KEYS[i],values[i]);
            e.putBoolean("enabled",active.isChecked());
            e.apply();
            status.setText(active.isChecked() ? "Ajustes guardados · efecto activado" : "Ajustes guardados · bypass");
            finish();
        });
        setContentView(root);
        sliderContainer=sliders;
    }

    private LinearLayout sliderContainer;
    private void rebuildSliders() {
        if(sliderContainer==null) return;
        sliderContainer.removeAllViews();
        for(int i=0;i<9;i++) addSlider(sliderContainer,i);
    }
    private void addSlider(LinearLayout parent,int index) {
        LinearLayout group=new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setPadding(dp(2),dp(8),dp(2),dp(5));
        TextView label=text("",12,true,Color.WHITE);
        updateLabel(label,index);
        group.addView(label);
        SeekBar seek=new SeekBar(this);
        int count=Math.round((MAX[index]-MIN[index])/STEP[index]);
        seek.setMax(count);
        seek.setProgress(Math.max(0,Math.min(count,Math.round((values[index]-MIN[index])/STEP[index]))));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int progress,boolean fromUser) {
                values[index]=MIN[index]+progress*STEP[index]; updateLabel(label,index);
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        group.addView(seek);
        parent.addView(group);
    }
    private void updateLabel(TextView v,int i) {
        String value=i==6 ? new String[]{"Wide","12 dB","24 dB","Elliptic"}[Math.max(0,Math.min(3,Math.round(values[i])))]
                : String.format(Locale.US,"%.2f %s",values[i],UNITS[i]);
        v.setText(NAMES[i]+"   "+value);
    }
    private void applyPreset(int id) {
        float[][] presets = {
            {78,0,-19.04f,-13.89f,1.47f,17,1,56,0},
            {68,0,-23,-14,1.35f,20,2,42,-1},
            {96,-2,-18,-13,1.5f,16,1,70,-1}
        };
        System.arraycopy(presets[id],0,values,0,9);
        rebuildSliders();
        status.setText("Perfil cargado: "+new String[]{"Neutro","Bafle PA","Compacto"}[id]+" · pulsa Guardar y aplicar");
    }
    private TextView text(String s,int size,boolean bold,int color) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    private Button button(String s) {
        Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setTextSize(11);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(42,65,96))); return b;
    }
    private int dp(int n) { return (int)(n*getResources().getDisplayMetrics().density+.5f); }
}

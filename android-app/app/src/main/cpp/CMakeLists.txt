cmake_minimum_required(VERSION 3.22.1)
project(ourplayer_jni LANGUAGES CXX)

add_library(player_jni SHARED player_jni.cpp)
target_include_directories(player_jni PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/../../../../../api/include)
target_compile_features(player_jni PRIVATE cxx_std_17)
target_compile_options(player_jni PRIVATE -Wall -Wextra)
target_link_libraries(player_jni PRIVATE android log dl)

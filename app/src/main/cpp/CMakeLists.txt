
cmake_minimum_required(VERSION 3.22.1)

project(UltronWhisper LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Disable unnecessary Whisper features
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(WHISPER_CURL OFF CACHE BOOL "" FORCE)
set(WHISPER_SDL2 OFF CACHE BOOL "" FORCE)

set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)

include(FetchContent)

FetchContent_Declare(
    whisper_cpp
    GIT_REPOSITORY https://github.com/ggml-org/whisper.cpp.git
    GIT_TAG v1.9.6
    GIT_SHALLOW TRUE
)

FetchContent_MakeAvailable(whisper_cpp)

add_library(
    whisper_jni
    SHARED
    whisper_jni.cpp
)

find_library(
    log-lib
    log
)

target_include_directories(
    whisper_jni
    PRIVATE
    ${whisper_cpp_SOURCE_DIR}/include
)

target_link_libraries(
    whisper_jni
    PRIVATE
    whisper
    android
    ${log-lib}
)

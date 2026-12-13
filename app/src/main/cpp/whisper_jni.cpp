
#include <jni.h>
#include <android/log.h>

#include <string>
#include <algorithm>

#include "whisper.h"

#define LOG_TAG "UltronWhisper"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static whisper_context* getContext(jlong handle) {
    return reinterpret_cast<whisper_context*>(handle);
}

// Load Whisper model
extern "C"
JNIEXPORT jlong JNICALL
Java_com_ultone_assistant_voice_WhisperNative_nativeInit(
        JNIEnv* env,
        jobject,
        jstring modelPath) {

    if (modelPath == nullptr) {
        return 0;
    }

    const char* path = env->GetStringUTFChars(modelPath, nullptr);

    whisper_context_params params =
            whisper_context_default_params();

    params.use_gpu = false;

    whisper_context* context =
            whisper_init_from_file_with_params(path, params);

    env->ReleaseStringUTFChars(modelPath, path);

    if (context == nullptr) {
        LOGE("Whisper model loading failed");
        return 0;
    }

    LOGI("Whisper model loaded successfully");

    return reinterpret_cast<jlong>(context);
}

// Transcribe audio and return recognized text
extern "C"
JNIEXPORT jstring JNICALL
Java_com_ultone_assistant_voice_WhisperNative_nativeTranscribe(
        JNIEnv* env,
        jobject,
        jlong contextHandle,
        jfloatArray audioData,
        jint threadCount,
        jstring language) {

    whisper_context* context = getContext(contextHandle);

    if (context == nullptr || audioData == nullptr) {
        return env->NewStringUTF("");
    }

    jsize audioLength = env->GetArrayLength(audioData);

    if (audioLength <= 0) {
        return env->NewStringUTF("");
    }

    jfloat* audio =
            env->GetFloatArrayElements(audioData, nullptr);

    if (audio == nullptr) {
        return env->NewStringUTF("");
    }

    const char* languageCode = nullptr;

    if (language != nullptr) {
        languageCode = env->GetStringUTFChars(language, nullptr);
    }

    whisper_full_params params =
            whisper_full_default_params(
                    WHISPER_SAMPLING_GREEDY
            );

    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;

    params.translate = false;
    params.no_context = true;
    params.single_segment = false;

    params.language =
            (languageCode != nullptr)
            ? languageCode
            : "auto";

    params.n_threads = std::max(
            1,
            std::min(static_cast<int>(threadCount), 4)
    );

    int result = whisper_full(
            context,
            params,
            audio,
            audioLength
    );

    env->ReleaseFloatArrayElements(
            audioData,
            audio,
            JNI_ABORT
    );

    if (languageCode != nullptr) {
        env->ReleaseStringUTFChars(language, languageCode);
    }

    if (result != 0) {
        LOGE("Transcription failed: %d", result);
        return env->NewStringUTF("");
    }

    std::string transcript;

    int segmentCount = whisper_full_n_segments(context);

    for (int i = 0; i < segmentCount; i++) {
        const char* segment =
                whisper_full_get_segment_text(context, i);

        if (segment != nullptr) {
            transcript += segment;
        }
    }

    return env->NewStringUTF(transcript.c_str());
}

// Release model memory
extern "C"
JNIEXPORT void JNICALL
Java_com_ultone_assistant_voice_WhisperNative_nativeFree(
        JNIEnv*,
        jobject,
        jlong contextHandle) {

    whisper_context* context = getContext(contextHandle);

    if (context != nullptr) {
        whisper_free(context);
        LOGI("Whisper model memory released");
    }
}

// Whisper library version
extern "C"
JNIEXPORT jstring JNICALL
Java_com_ultone_assistant_voice_WhisperNative_nativeVersion(
        JNIEnv* env,
        jobject) {

    return env->NewStringUTF(whisper_version());
}

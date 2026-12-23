#include <android/log.h>
#include <dlfcn.h>
#include <jni.h>

#include <algorithm>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

namespace {

constexpr const char* kLogTag = "StozharLlm";
constexpr int kPieceBufferSize = 256;
constexpr int kRepeatPenaltyLastN = 64;
constexpr int kStopEndOfGeneration = 0;
constexpr int kStopMaxTokens = 1;
constexpr int kStopCancelled = 2;
constexpr int kStopContextLimit = 3;
constexpr int kStopError = -1;

jclass g_sink_class = nullptr;
jmethodID g_on_token_method = nullptr;
jclass g_exception_class = nullptr;

std::once_flag g_backend_once;

struct Session {
    llama_model* model = nullptr;
    llama_context* ctx = nullptr;
    const llama_vocab* vocab = nullptr;
    llama_batch_ext* batch = nullptr;
    int n_ctx = 0;
    int n_batch = 0;
    std::atomic<bool> cancel_requested{false};
    std::atomic<bool> generating{false};

    ~Session() {
        if (batch != nullptr) {
            llama_batch_ext_free(batch);
        }
        if (ctx != nullptr) {
            llama_free(ctx);
        }
        if (model != nullptr) {
            llama_model_free(model);
        }
    }
};

struct GeneratingGuard {
    Session* session;

    explicit GeneratingGuard(Session* value) : session(value) {}
    ~GeneratingGuard() {
        // The cancel flag is intentionally not cleared here: it is cleared by
        // nativeResetCancel before the next generation is published, so a
        // cancel request that races with the end of a generation cannot leak
        // into the next one and a cancel during teardown is never lost.
        session->generating.store(false);
    }
};

struct SamplerGuard {
    llama_sampler* sampler = nullptr;

    SamplerGuard() = default;
    ~SamplerGuard() {
        if (sampler != nullptr) {
            llama_sampler_free(sampler);
        }
    }
    SamplerGuard(const SamplerGuard&) = delete;
    SamplerGuard& operator=(const SamplerGuard&) = delete;
};

void throw_native_exception(JNIEnv* env, const char* message) {
    if (env->ExceptionCheck()) {
        return;
    }
    if (g_exception_class != nullptr) {
        env->ThrowNew(g_exception_class, message);
        return;
    }
    jclass cls = env->FindClass("ua/stozhar/core/llm/LlmNativeException");
    if (cls != nullptr) {
        env->ThrowNew(cls, message);
        env->DeleteLocalRef(cls);
    }
}

std::string jstring_to_utf8(JNIEnv* env, jstring value) {
    if (value == nullptr) {
        return {};
    }
    const jsize length = env->GetStringLength(value);
    const jchar* chars = env->GetStringChars(value, nullptr);
    if (chars == nullptr) {
        return {};
    }
    std::string out;
    out.reserve(static_cast<size_t>(length) * 3);
    for (jsize i = 0; i < length; ++i) {
        uint32_t cp = chars[i];
        if (cp >= 0xD800 && cp <= 0xDBFF && i + 1 < length) {
            const uint32_t low = chars[i + 1];
            if (low >= 0xDC00 && low <= 0xDFFF) {
                cp = 0x10000 + ((cp - 0xD800) << 10) + (low - 0xDC00);
                ++i;
            }
        }
        if (cp < 0x80) {
            out.push_back(static_cast<char>(cp));
        } else if (cp < 0x800) {
            out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else if (cp < 0x10000) {
            out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        } else {
            out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
    }
    env->ReleaseStringChars(value, chars);
    return out;
}

// Length of the longest prefix that ends on a complete UTF-8 code point.
// Token pieces may split multi-byte characters; only complete characters are
// emitted to Kotlin so every streamed chunk is valid text.
size_t utf8_complete_prefix_len(const std::string& text) {
    size_t i = 0;
    while (i < text.size()) {
        const auto lead = static_cast<unsigned char>(text[i]);
        size_t needed = 1;
        if (lead < 0x80) {
            needed = 1;
        } else if ((lead >> 5) == 0x6) {
            needed = 2;
        } else if ((lead >> 4) == 0xE) {
            needed = 3;
        } else if ((lead >> 3) == 0x1E) {
            needed = 4;
        } else {
            // Invalid lead byte: pass it through as a single byte.
            ++i;
            continue;
        }
        if (i + needed > text.size()) {
            return i;
        }
        bool valid = true;
        for (size_t k = 1; k < needed; ++k) {
            if ((static_cast<unsigned char>(text[i + k]) & 0xC0) != 0x80) {
                valid = false;
                break;
            }
        }
        i += valid ? needed : 1;
    }
    return i;
}

struct TokenEmitter {
    JNIEnv* env = nullptr;
    jobject sink = nullptr;
    std::string pending;
    bool failed = false;

    void emit(const char* data, size_t len) {
        if (failed || len == 0) {
            return;
        }
        jbyteArray array = env->NewByteArray(static_cast<jsize>(len));
        if (array == nullptr) {
            failed = true;
            return;
        }
        env->SetByteArrayRegion(
            array, 0, static_cast<jsize>(len), reinterpret_cast<const jbyte*>(data));
        env->CallVoidMethod(sink, g_on_token_method, array);
        env->DeleteLocalRef(array);
        if (env->ExceptionCheck()) {
            failed = true;
        }
    }

    void append(const char* data, size_t len) {
        pending.append(data, len);
        const size_t complete = utf8_complete_prefix_len(pending);
        if (complete > 0) {
            emit(pending.data(), complete);
            pending.erase(0, complete);
        }
    }

    void flush() {
        if (pending.empty()) {
            return;
        }
        // Generation can stop on MAX_TOKENS/CONTEXT_LIMIT in the middle of a
        // multi-byte code point. Emit only complete characters and drop the
        // incomplete trailing sequence so every chunk stays valid UTF-8.
        const size_t complete = utf8_complete_prefix_len(pending);
        if (complete > 0) {
            emit(pending.data(), complete);
        }
        pending.clear();
    }
};

bool abort_callback(void* data) {
    auto* session = static_cast<Session*>(data);
    return session != nullptr && session->cancel_requested.load();
}

void log_callback(enum ggml_log_level level, const char* text, void* /*user_data*/) {
    if (text == nullptr) {
        return;
    }
    int priority = ANDROID_LOG_DEBUG;
    switch (level) {
        case GGML_LOG_LEVEL_ERROR:
            priority = ANDROID_LOG_ERROR;
            break;
        case GGML_LOG_LEVEL_WARN:
            priority = ANDROID_LOG_WARN;
            break;
        case GGML_LOG_LEVEL_INFO:
            priority = ANDROID_LOG_INFO;
            break;
        default:
            priority = ANDROID_LOG_DEBUG;
            break;
    }
    __android_log_write(priority, kLogTag, text);
}

void ensure_backend_initialized() {
    std::call_once(g_backend_once, []() {
        llama_log_set(log_callback, nullptr);
        llama_backend_init();
    });
}

// Returns the raw llama_process result: 0 = ok, 1 = no KV slot, 2 = aborted,
// negative = invalid batch/fatal error. -1 also signals an invalid batch entry.
int32_t process_chunk(Session* session, const llama_token* tokens, int n_tokens, int pos_start) {
    llama_batch_ext_clear(session->batch);
    int32_t last_index = -1;
    for (int i = 0; i < n_tokens; ++i) {
        const int32_t index = llama_batch_ext_add_token(session->batch, 0, tokens[i]);
        if (index < 0) {
            return -1;
        }
        last_index = index;
        llama_pos pos = pos_start + i;
        llama_batch_ext_set_pos(session->batch, index, &pos);
    }
    if (last_index < 0) {
        return -1;
    }
    llama_batch_ext_set_output_logits(session->batch, last_index, true);
    return llama_process(session->ctx, LLAMA_PROCESS_TYPE_DECODE, session->batch);
}

bool token_to_piece(const llama_vocab* vocab, llama_token token, std::string* out) {
    char buffer[kPieceBufferSize];
    int32_t length = llama_token_to_piece(vocab, token, buffer, sizeof(buffer), 0, true);
    if (length >= 0) {
        out->assign(buffer, static_cast<size_t>(length));
        return true;
    }
    out->resize(static_cast<size_t>(-length));
    length = llama_token_to_piece(vocab, token, out->data(), static_cast<int32_t>(out->size()), 0, true);
    if (length < 0) {
        return false;
    }
    out->resize(static_cast<size_t>(length));
    return true;
}

jlong pack_result(int status, int generated_tokens) {
    const auto high = static_cast<jlong>(static_cast<uint32_t>(generated_tokens));
    const auto low = static_cast<jlong>(static_cast<uint32_t>(status));
    return (high << 32) | low;
}

llama_sampler* build_sampler(
    const llama_vocab* vocab,
    jfloat temperature,
    jint top_k,
    jfloat top_p,
    jfloat repeat_penalty,
    jint seed) {
    auto chain_params = llama_sampler_chain_default_params();
    chain_params.no_perf = true;
    llama_sampler* chain = llama_sampler_chain_init(chain_params);
    if (chain == nullptr) {
        return nullptr;
    }
    const int32_t n_vocab = llama_vocab_n_tokens(vocab);
    if (repeat_penalty > 0.0f && repeat_penalty != 1.0f) {
        llama_sampler_chain_add(
            chain,
            llama_sampler_init_penalties(
                n_vocab, kRepeatPenaltyLastN, repeat_penalty, 0.0f, 0.0f));
    }
    if (top_k > 0) {
        llama_sampler_chain_add(chain, llama_sampler_init_top_k(top_k));
    }
    if (top_p > 0.0f && top_p < 1.0f) {
        llama_sampler_chain_add(chain, llama_sampler_init_top_p(top_p, 1));
    }
    if (temperature <= 0.0f) {
        llama_sampler_chain_add(chain, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(chain, llama_sampler_init_temp(temperature));
        llama_sampler_chain_add(
            chain, llama_sampler_init_dist(seed >= 0 ? static_cast<uint32_t>(seed) : LLAMA_DEFAULT_SEED));
    }
    return chain;
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK || env == nullptr) {
        return JNI_ERR;
    }
    jclass sink_class = env->FindClass("ua/stozhar/core/llm/LlmTokenSink");
    if (sink_class == nullptr) {
        env->ExceptionClear();
        __android_log_print(ANDROID_LOG_ERROR, kLogTag, "LlmTokenSink class not found");
        return JNI_ERR;
    }
    g_sink_class = static_cast<jclass>(env->NewGlobalRef(sink_class));
    g_on_token_method = env->GetMethodID(g_sink_class, "onToken", "([B)V");
    env->DeleteLocalRef(sink_class);
    if (g_on_token_method == nullptr) {
        env->ExceptionClear();
        return JNI_ERR;
    }
    jclass exception_class = env->FindClass("ua/stozhar/core/llm/LlmNativeException");
    if (exception_class == nullptr) {
        env->ExceptionClear();
        return JNI_ERR;
    }
    g_exception_class = static_cast<jclass>(env->NewGlobalRef(exception_class));
    env->DeleteLocalRef(exception_class);
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jlong JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeLoad(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring j_model_path,
    jint context_size,
    jint batch_size,
    jint thread_count) {
    const std::string model_path = jstring_to_utf8(env, j_model_path);
    if (model_path.empty()) {
        throw_native_exception(env, "Model path is empty");
        return 0;
    }
    if (context_size <= 0 || batch_size <= 0 || thread_count <= 0) {
        throw_native_exception(env, "Invalid engine configuration");
        return 0;
    }

    ensure_backend_initialized();

    auto* session = new Session();
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;
    model_params.use_extra_bufts = false;
    session->model = llama_model_load_from_file(model_path.c_str(), model_params);
    if (session->model == nullptr) {
        delete session;
        throw_native_exception(env, ("Unable to load model: " + model_path).c_str());
        return 0;
    }
    session->vocab = llama_model_get_vocab(session->model);

    llama_context_params context_params = llama_context_default_params();
    context_params.n_ctx = static_cast<uint32_t>(context_size);
    context_params.n_batch = static_cast<uint32_t>(batch_size);
    context_params.n_ubatch = static_cast<uint32_t>(std::min(batch_size, 512));
    context_params.n_threads = thread_count;
    context_params.n_threads_batch = thread_count;
    context_params.no_perf = true;
    context_params.abort_callback = abort_callback;
    context_params.abort_callback_data = session;

    session->ctx = llama_init_from_model(session->model, context_params);
    if (session->ctx == nullptr) {
        delete session;
        throw_native_exception(env, "Unable to create llama context");
        return 0;
    }
    session->n_ctx = static_cast<int>(llama_n_ctx(session->ctx));
    session->n_batch = static_cast<int>(llama_n_batch(session->ctx));
    session->batch = llama_batch_ext_init(session->ctx);
    if (session->batch == nullptr) {
        delete session;
        throw_native_exception(env, "Unable to allocate llama batch");
        return 0;
    }
    return reinterpret_cast<jlong>(session);
}

extern "C" JNIEXPORT jlong JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeGenerate(
    JNIEnv* env,
    jobject /*thiz*/,
    jlong handle,
    jstring j_prompt,
    jint max_tokens,
    jfloat temperature,
    jint top_k,
    jfloat top_p,
    jfloat repeat_penalty,
    jint seed,
    jobject sink) {
    auto* session = reinterpret_cast<Session*>(handle);
    if (session == nullptr) {
        throw_native_exception(env, "Engine is not loaded");
        return pack_result(kStopError, 0);
    }
    if (sink == nullptr) {
        throw_native_exception(env, "Token sink is required");
        return pack_result(kStopError, 0);
    }
    if (max_tokens <= 0) {
        throw_native_exception(env, "maxTokens must be positive");
        return pack_result(kStopError, 0);
    }
    bool expected = false;
    if (!session->generating.compare_exchange_strong(expected, true)) {
        throw_native_exception(env, "Generation is already running");
        return pack_result(kStopError, 0);
    }
    GeneratingGuard generating_guard(session);
    // The cancel flag is sticky for the whole generation: Kotlin clears it
    // with nativeResetCancel before publishing the generation, so a cancel
    // arriving before this call started is not wiped here.

    const std::string prompt = jstring_to_utf8(env, j_prompt);
    int32_t n_prompt = -llama_tokenize(
        session->vocab, prompt.data(), static_cast<int32_t>(prompt.size()), nullptr, 0, true, true);
    if (n_prompt <= 0) {
        throw_native_exception(env, "Failed to tokenize prompt");
        return pack_result(kStopError, 0);
    }
    std::vector<llama_token> prompt_tokens(static_cast<size_t>(n_prompt));
    const int32_t tokenized = llama_tokenize(
        session->vocab,
        prompt.data(),
        static_cast<int32_t>(prompt.size()),
        prompt_tokens.data(),
        n_prompt,
        true,
        true);
    if (tokenized < 0) {
        throw_native_exception(env, "Failed to tokenize prompt");
        return pack_result(kStopError, 0);
    }
    prompt_tokens.resize(static_cast<size_t>(tokenized));
    if (static_cast<int>(prompt_tokens.size()) >= session->n_ctx) {
        throw_native_exception(env, "Prompt exceeds the context size");
        return pack_result(kStopError, 0);
    }

    llama_memory_clear(llama_get_memory(session->ctx), true);

    SamplerGuard sampler_guard;
    sampler_guard.sampler = build_sampler(
        session->vocab, temperature, top_k, top_p, repeat_penalty, seed);
    if (sampler_guard.sampler == nullptr) {
        throw_native_exception(env, "Failed to create sampler");
        return pack_result(kStopError, 0);
    }

    TokenEmitter emitter;
    emitter.env = env;
    emitter.sink = sink;

    int status = kStopError;
    int generated = 0;
    int n_pos = 0;
    bool abort_with_exception = false;

    size_t offset = 0;
    while (offset < prompt_tokens.size()) {
        if (session->cancel_requested.load()) {
            status = kStopCancelled;
            break;
        }
        const int chunk = static_cast<int>(std::min<size_t>(
            static_cast<size_t>(session->n_batch), prompt_tokens.size() - offset));
        const int32_t rc = process_chunk(session, prompt_tokens.data() + offset, chunk, n_pos);
        if (rc == 2) {
            status = kStopCancelled;
            break;
        }
        if (rc != 0) {
            throw_native_exception(env, "Failed to process prompt batch");
            abort_with_exception = true;
            break;
        }
        offset += static_cast<size_t>(chunk);
        n_pos += chunk;
    }

    if (!abort_with_exception && status != kStopCancelled && offset >= prompt_tokens.size()) {
        for (;;) {
            if (session->cancel_requested.load()) {
                status = kStopCancelled;
                break;
            }
            if (generated >= max_tokens) {
                status = kStopMaxTokens;
                break;
            }
            const llama_token next = llama_sampler_sample(sampler_guard.sampler, session->ctx, -1);
            if (next == LLAMA_TOKEN_NULL) {
                throw_native_exception(env, "Sampling failed");
                abort_with_exception = true;
                break;
            }
            if (llama_vocab_is_eog(session->vocab, next)) {
                status = kStopEndOfGeneration;
                break;
            }
            std::string piece;
            if (!token_to_piece(session->vocab, next, &piece)) {
                throw_native_exception(env, "Failed to decode token");
                abort_with_exception = true;
                break;
            }
            emitter.append(piece.data(), piece.size());
            if (emitter.failed) {
                // A JNI exception from the Kotlin callback is already pending.
                status = kStopError;
                break;
            }
            ++generated;
            if (generated >= max_tokens) {
                status = kStopMaxTokens;
                break;
            }
            if (session->cancel_requested.load()) {
                status = kStopCancelled;
                break;
            }
            if (n_pos >= session->n_ctx) {
                status = kStopContextLimit;
                break;
            }

            llama_batch_ext_clear(session->batch);
            const int32_t index = llama_batch_ext_add_token(session->batch, 0, next);
            if (index < 0) {
                throw_native_exception(env, "Failed to add token to batch");
                abort_with_exception = true;
                break;
            }
            llama_pos pos = n_pos;
            llama_batch_ext_set_pos(session->batch, index, &pos);
            llama_batch_ext_set_output_logits(session->batch, index, true);
            const int32_t rc = llama_process(session->ctx, LLAMA_PROCESS_TYPE_DECODE, session->batch);
            if (rc == 2) {
                status = kStopCancelled;
                break;
            }
            if (rc != 0) {
                throw_native_exception(env, "llama_process failed during generation");
                abort_with_exception = true;
                break;
            }
            ++n_pos;
        }
    }

    if (!abort_with_exception && !emitter.failed && status != kStopCancelled) {
        emitter.flush();
    }
    return pack_result(status, generated);
}

extern "C" JNIEXPORT void JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeCancel(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle) {
    auto* session = reinterpret_cast<Session*>(handle);
    if (session != nullptr) {
        session->cancel_requested.store(true);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeResetCancel(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle) {
    auto* session = reinterpret_cast<Session*>(handle);
    if (session != nullptr) {
        session->cancel_requested.store(false);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeUnload(
    JNIEnv* env,
    jobject /*thiz*/,
    jlong handle) {
    auto* session = reinterpret_cast<Session*>(handle);
    if (session == nullptr) {
        return;
    }
    if (session->generating.load()) {
        throw_native_exception(env, "Cannot unload while generating");
        return;
    }
    delete session;
}

extern "C" JNIEXPORT void JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeTrimHeap(
    JNIEnv* /*env*/,
    jobject /*thiz*/) {
    using TrimFunction = int (*)(size_t);
    void* symbol = dlsym(RTLD_DEFAULT, "malloc_trim");
    if (symbol != nullptr) {
        auto trim = reinterpret_cast<TrimFunction>(symbol);
        trim(0);
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_ua_stozhar_core_llm_JniLlmBridge_nativeVersion(
    JNIEnv* env,
    jobject /*thiz*/) {
    return env->NewStringUTF(llama_version());
}

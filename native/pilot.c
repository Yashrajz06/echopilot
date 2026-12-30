#include <stdlib.h>
#include <string.h>
#include <jni.h>
#include "tinyasr.h"

/* One bounded voice request per invocation. Return UTF-8 bytes, not JNI modified UTF-8. */
JNIEXPORT jbyteArray JNICALL Java_dev_echopilot_TinySpeech_decode(
    JNIEnv *env, jobject self, jstring path, jstring vad, jstring language, jfloatArray audio) {
    (void)self;
    jsize n = (*env)->GetArrayLength(env, audio);
    if (n < 1 || n > 16000 * 12) return NULL;
    char err[512] = {0};
    jbyteArray result = NULL;
    const char *p = (*env)->GetStringUTFChars(env, path, NULL);
    if (!p) return NULL;
    const char *v = (*env)->GetStringUTFChars(env, vad, NULL);
    tinyasr_models *model = v ? tinyasr_load_file(p,v,err,sizeof(err)) : NULL;
    (*env)->ReleaseStringUTFChars(env, path, p);
    if (v) (*env)->ReleaseStringUTFChars(env, vad, v);
    if (!model) return NULL;
    tinyasr_set_threads(model,2);
    const char *lang = (*env)->GetStringUTFChars(env, language, NULL);
    tinyasr_file *file = lang ? tinyasr_file_new(model,lang,4,err,sizeof(err)) : NULL;
    if (lang) (*env)->ReleaseStringUTFChars(env, language, lang);
    if (file) {
        float *pcm = malloc(sizeof(float) * n);
        char *buffer = malloc(65536);
        if (pcm && buffer) {
            (*env)->GetFloatArrayRegion(env,audio,0,n,pcm);
            tinyasr_file_push(file,pcm,n);
            tinyasr_file_finish(file);
            const char *part;
            size_t size=0;
            while ((part=tinyasr_file_next(file))) {
                size_t len = strlen(part);
                if (size+len+1>65536) { size=0; break; }
                memcpy(buffer+size,part,len);
                size+=len;
                buffer[size++]='\n';
            }
            result=(*env)->NewByteArray(env,(jsize)size);
            if (result && size) (*env)->SetByteArrayRegion(env,result,0,(jsize)size,(const jbyte*)buffer);
        }
        free(pcm);
        free(buffer);
        tinyasr_file_free(file);
    }
    tinyasr_free(model);
    return result;
}

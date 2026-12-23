/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

#include <nativehelper/JNIHelp.h>
#include <nativehelper/ScopedUtfChars.h>

#include "core_jni_helpers.h"

namespace android {

// JNI may write android.os.Build's write-protected static final fields, which reflection may not
// in apps targeting an SDK above 36 (see art/runtime/art_field-inl.h IsWriteProtected()).
static jboolean setBuildString(JNIEnv* env, jclass, jstring field, jstring value) {
    if (field == nullptr) return JNI_FALSE;
    ScopedUtfChars name(env, field);
    if (name.c_str() == nullptr) return JNI_FALSE;
    jclass build = env->FindClass("android/os/Build");
    if (build == nullptr) {
        env->ExceptionClear();
        return JNI_FALSE;
    }
    jfieldID id = env->GetStaticFieldID(build, name.c_str(), "Ljava/lang/String;");
    if (id == nullptr) {
        env->ExceptionClear();
        env->DeleteLocalRef(build);
        return JNI_FALSE;
    }
    env->SetStaticObjectField(build, id, value);
    env->DeleteLocalRef(build);
    return JNI_TRUE;
}

static const JNINativeMethod gMethods[] = {
        {"nSetBuildString", "(Ljava/lang/String;Ljava/lang/String;)Z", (void*)setBuildString},
};

int register_com_android_internal_util_alpha_BuildFieldWriter(JNIEnv* env) {
    return RegisterMethodsOrDie(env, "com/android/internal/util/alpha/BuildFieldWriter", gMethods,
                                NELEM(gMethods));
}

} // namespace android

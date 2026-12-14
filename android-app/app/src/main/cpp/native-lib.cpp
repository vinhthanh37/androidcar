#include <jni.h>
#include <string>
#include <vector>
#include <android/log.h>

#define LOG_TAG "AutoCarNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {
    // Plaintext key: "AutoCarOS_2026_SQLCipher_Key_#91" XORed with 0x5A
    // Must match SQLCIPHER_KEY in /scripts/build_camera_db.py
    constexpr uint8_t XOR_MASK = 0x5A;
    constexpr uint8_t OBFUSCATED_DB_KEY[] = {
        'A' ^ 0x5A, 'u' ^ 0x5A, 't' ^ 0x5A, 'o' ^ 0x5A, 'C' ^ 0x5A, 'a' ^ 0x5A, 'r' ^ 0x5A, 'O' ^ 0x5A,
        'S' ^ 0x5A, '_' ^ 0x5A, '2' ^ 0x5A, '0' ^ 0x5A, '2' ^ 0x5A, '6' ^ 0x5A, '_' ^ 0x5A, 'S' ^ 0x5A,
        'Q' ^ 0x5A, 'L' ^ 0x5A, 'C' ^ 0x5A, 'i' ^ 0x5A, 'p' ^ 0x5A, 'h' ^ 0x5A, 'e' ^ 0x5A, 'r' ^ 0x5A,
        '_' ^ 0x5A, 'K' ^ 0x5A, 'e' ^ 0x5A, 'y' ^ 0x5A, '_' ^ 0x5A, '#' ^ 0x5A, '9' ^ 0x5A, '1' ^ 0x5A
    };

    // Replace with your real Release Keystore SHA-256 fingerprint (uppercase hex without colons)
    // Example: "A1B2C3D4..."
    const char* EXPECTED_APK_SHA256 = "17806024C88B13BBF36D5CD17610F316ABB7FB801870B09CBA8AC21D830D4CC9";
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_autocar_os_core_security_NativeBridge_getSqlCipherKey(
        JNIEnv* env,
        jobject /* thiz */) {
    std::string decoded;
    decoded.reserve(sizeof(OBFUSCATED_DB_KEY));
    for (uint8_t b : OBFUSCATED_DB_KEY) {
        decoded.push_back(static_cast<char>(b ^ XOR_MASK));
    }
    return env->NewStringUTF(decoded.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_autocar_os_core_security_NativeBridge_verifyAppIntegrity(
        JNIEnv* env,
        jobject /* thiz */,
        jobject context) {
    if (context == nullptr) {
        return JNI_FALSE;
    }

    // In Demo/Placeholder mode, allow execution so developers can run debug builds
    std::string expected(EXPECTED_APK_SHA256);
    if (expected.rfind("PLACEHOLDER_", 0) == 0) {
        return JNI_TRUE;
    }

    // Query PackageManager -> PackageInfo -> signingInfo / signatures -> MessageDigest("SHA-256")
    jclass contextClass = env->GetObjectClass(context);
    jmethodID getPkgMgr = env->GetMethodID(contextClass, "getPackageManager", "()Landroid/content/pm/PackageManager;");
    jmethodID getPkgName = env->GetMethodID(contextClass, "getPackageName", "()Ljava/lang/String;");
    jobject pkgMgr = env->CallObjectMethod(context, getPkgMgr);
    jstring pkgName = static_cast<jstring>(env->CallObjectMethod(context, getPkgName));

    jclass pkgMgrClass = env->GetObjectClass(pkgMgr);
    // GET_SIGNING_CERTIFICATES = 0x08000000 (API 28+), GET_SIGNATURES = 0x00000040 (API 26-27)
    jclass buildVersionClass = env->FindClass("android/os/Build$VERSION");
    jfieldID sdkIntField = env->GetStaticFieldID(buildVersionClass, "SDK_INT", "I");
    jint sdkInt = env->GetStaticIntField(buildVersionClass, sdkIntField);

    jmethodID getPkgInfo = env->GetMethodID(
        pkgMgrClass,
        "getPackageInfo",
        "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;"
    );

    jobjectArray signatures = nullptr;
    if (sdkInt >= 28) {
        jobject pkgInfo = env->CallObjectMethod(pkgMgr, getPkgInfo, pkgName, 0x08000000);
        if (pkgInfo != nullptr) {
            jclass pkgInfoClass = env->GetObjectClass(pkgInfo);
            jfieldID signingInfoField = env->GetFieldID(pkgInfoClass, "signingInfo", "Landroid/content/pm/SigningInfo;");
            jobject signingInfo = env->GetObjectField(pkgInfo, signingInfoField);
            if (signingInfo != nullptr) {
                jclass signingInfoClass = env->GetObjectClass(signingInfo);
                jmethodID getApkContentsSigners = env->GetMethodID(
                    signingInfoClass, "getApkContentsSigners", "()[Landroid/content/pm/Signature;");
                signatures = static_cast<jobjectArray>(env->CallObjectMethod(signingInfo, getApkContentsSigners));
            }
        }
    } else {
        jobject pkgInfo = env->CallObjectMethod(pkgMgr, getPkgInfo, pkgName, 0x00000040);
        if (pkgInfo != nullptr) {
            jclass pkgInfoClass = env->GetObjectClass(pkgInfo);
            jfieldID sigsField = env->GetFieldID(pkgInfoClass, "signatures", "[Landroid/content/pm/Signature;");
            signatures = static_cast<jobjectArray>(env->GetObjectField(pkgInfo, sigsField));
        }
    }

    if (signatures == nullptr || env->GetArrayLength(signatures) == 0) {
        return JNI_FALSE;
    }

    jobject firstSig = env->GetObjectArrayElement(signatures, 0);
    jclass sigClass = env->GetObjectClass(firstSig);
    jmethodID toByteArray = env->GetMethodID(sigClass, "toByteArray", "()[B");
    jbyteArray sigBytes = static_cast<jbyteArray>(env->CallObjectMethod(firstSig, toByteArray));

    jclass mdClass = env->FindClass("java/security/MessageDigest");
    jmethodID getInstance = env->GetStaticMethodID(mdClass, "getInstance", "(Ljava/lang/String;)Ljava/security/MessageDigest;");
    jstring sha256Str = env->NewStringUTF("SHA-256");
    jobject md = env->CallStaticObjectMethod(mdClass, getInstance, sha256Str);
    jmethodID digestMethod = env->GetMethodID(mdClass, "digest", "([B)[B");
    jbyteArray digestBytes = static_cast<jbyteArray>(env->CallObjectMethod(md, digestMethod, sigBytes));

    jsize len = env->GetArrayLength(digestBytes);
    std::vector<jbyte> buf(len);
    env->GetByteArrayRegion(digestBytes, 0, len, buf.data());

    static const char hexChars[] = "0123456789ABCDEF";
    std::string actualHex;
    actualHex.reserve(len * 2);
    for (jbyte b : buf) {
        uint8_t ub = static_cast<uint8_t>(b);
        actualHex.push_back(hexChars[(ub >> 4) & 0x0F]);
        actualHex.push_back(hexChars[ub & 0x0F]);
    }

    return (actualHex == expected) ? JNI_TRUE : JNI_FALSE;
}

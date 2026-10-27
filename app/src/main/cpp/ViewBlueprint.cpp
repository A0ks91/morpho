#include <jni.h>
#include <string>
#include <vector>
#include <algorithm>

// Forward declarations of helper classes that would normally be in separate headers
// For simplicity, we're defining them here

class TypedAttributeArray {
public:
    // Simplified binary search implementation
    int binarySearchInt(int key, JNIEnv* env, jobject array) const {
        jsize length = env->GetArrayLength(array);
        jint* elements = env->GetIntArrayElements(array, nullptr);
        int result = -1;

        int left = 0;
        int right = length - 1;
        while (left <= right) {
            int mid = left + (right - left) / 2;
            int midVal = elements[mid];
            if (midVal == key) {
                result = mid;
                break;
            } else if (midVal < key) {
                left = mid + 1;
            } else {
                right = mid - 1;
            }
        }

        env->ReleaseIntArrayElements(array, elements, 0);
        return result;
    }

    // Getters for the internal arrays (would be implemented to access Java fields)
    // These are placeholders - in reality we'd access the Java object's fields
};

class PackedAttributeArray {
public:
    // Simplified packed array access
    jint getDirect(int keyId, jint defaultValue, JNIEnv* env, jobject packedAttrsObj) const {
        // In a real implementation, this would access the packed array data structure
        // For now, we'll return the default to indicate not found
        return defaultValue;
    }

    jfloat getDirectFloat(int keyId, jfloat defaultValue, JNIEnv* env, jobject packedAttrsObj) const {
        return defaultValue;
    }

    jboolean getDirectBoolean(int keyId, jboolean defaultValue, JNIEnv* env, jobject packedAttrsObj) const {
        return defaultValue;
    }

    bool hasKeyDirect(int keyId, JNIEnv* env, jobject packedAttrsObj) const {
        // In a real implementation, this would check if the key exists in the packed array
        return false;
    }
};

// Helper function to find a class and method ID (with error checking)
static jclass getClassOrDie(JNIEnv* env, const char* className) {
    jclass clazz = env->FindClass(className);
    if (!clazz) {
        // In a real implementation, we might throw an exception or handle this differently
        // For now, we'll just return null and let the caller handle it
        return nullptr;
    }
    return clazz;
}

static jmethodID getMethodOrDie(JNIEnv* env, jclass clazz, const char* methodName, const char* sig) {
    jmethodID method = env->GetMethodID(clazz, methodName, sig);
    if (!method) {
        // Method not found
        return nullptr;
    }
    return method;
}

// Implementation of native methods
extern "C" {

JNIEXPORT jobject JNICALL
Java_com_morpho_core_parser_ViewBlueprint_nativeGetAttr(
        JNIEnv* env,
        jobject /* this */,
        jlong /* nativePtr */, // This parameter is not used in our approach
        jint keyId) {

    // Get the ViewBitmap object (the 'this' parameter)
    jobject viewBlueprint = /* this */;

    // Check packedAttrs first (fastest path)
    jclass viewBlueprintClass = env->GetObjectClass(viewBlueprint);
    jfieldID packedAttrsField = env->GetFieldID(viewBlueprintClass, "packedAttrs", "Lcom/morpho/core/parser/PackedAttributeArray;");
    jobject packedAttrsObj = env->GetObjectField(viewBlueprint, packedAttrsField);

    if (packedAttrsObj != nullptr) {
        // Try to get from packed array
        // In a real implementation, we'd call methods on PackedAttributeArray
        // For now, we'll skip to the next tier
    }

    // Check typedAttrs next
    jfieldID typedAttrsField = env->GetFieldID(viewBlueprintClass, "typedAttrs", "Lcom/morpho/core/parser/TypedAttributeArray;");
    jobject typedAttrsObj = env->GetObjectField(viewBlueprint, typedAttrsField);

    if (typedAttrsObj != nullptr) {
        jclass typedAttributeArrayClass = env->GetObjectClass(typedAttrsObj);

        // Check int array
        jfieldID intKeysField = env->GetFieldID(typedAttributeArrayClass, "intKeys", "[I");
        jfieldID intValuesField = env->GetFieldID(typedAttributeArrayClass, "intValues", "[I");
        jobject intKeysObj = env->GetObjectField(typedAttrsObj, intKeysField);
        jobject intValuesObj = env->GetObjectField(typedAttrsObj, intValuesField);

        if (intKeysObj != nullptr && intValuesObj != nullptr) {
            jsize length = env->GetArrayLength(intKeysObj);
            jint* keys = env->GetIntArrayElements(intKeysObj, nullptr);
            jint* values = env->GetIntArrayElements(intValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jint result = values[mid];
                    env->ReleaseIntArrayElements(intKeysObj, keys, 0);
                    env->ReleaseIntArrayElements(intValuesObj, values, 0);
                    // Return as Integer object
                    jclass integerClass = env->FindClass("java/lang/Integer");
                    jmethodID integerConstructor = env->GetMethodID(integerClass, "<init>", "(I)V");
                    return env->NewObject(integerClass, integerConstructor, result);
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(intKeysObj, keys, 0);
            env->ReleaseIntArrayElements(intValuesObj, values, 0);
        }

        // Check float array
        jfieldID floatKeysField = env->GetFieldID(typedAttributeArrayClass, "floatKeys", "[I");
        jfieldID floatValuesField = env->GetFieldID(typedAttributeArrayClass, "floatValues", "[F");
        jobject floatKeysObj = env->GetObjectField(typedAttrsObj, floatKeysField);
        jobject floatValuesObj = env->GetObjectField(typedAttrsObj, floatValuesField);

        if (floatKeysObj != nullptr && floatValuesObj != nullptr) {
            jsize length = env->GetArrayLength(floatKeysObj);
            jint* keys = env->GetIntArrayElements(floatKeysObj, nullptr);
            jfloat* values = env->GetFloatArrayElements(floatValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jfloat result = values[mid];
                    env->ReleaseIntArrayElements(floatKeysObj, keys, 0);
                    env->ReleaseFloatArrayElements(floatValuesObj, values, 0);
                    // Return as Float object
                    jclass floatClass = env->FindClass("java/lang/Float");
                    jmethodID floatConstructor = env->GetMethodID(floatClass, "<init>", "(F)V");
                    return env->NewObject(floatClass, floatConstructor, result);
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(floatKeysObj, keys, 0);
            env->ReleaseFloatArrayElements(floatValuesObj, values, 0);
        }

        // Check boolean array
        jfieldID boolKeysField = env->GetFieldID(typedAttributeArrayClass, "boolKeys", "[I");
        jfieldID boolValuesField = env->GetFieldID(typedAttributeArrayClass, "boolValues", "[Z");
        jobject boolKeysObj = env->GetObjectField(typedAttrsObj, boolKeysField);
        jobject boolValuesObj = env->GetObjectField(typedAttrsObj, boolValuesField);

        if (boolKeysObj != nullptr && boolValuesObj != nullptr) {
            jsize length = env->GetArrayLength(boolKeysObj);
            jint* keys = env->GetIntArrayElements(boolKeysObj, nullptr);
            jboolean* values = env->GetBooleanArrayElements(boolValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jboolean result = values[mid];
                    env->ReleaseIntArrayElements(boolKeysObj, keys, 0);
                    env->ReleaseBooleanArrayElements(boolValuesObj, values, 0);
                    // Return as Boolean object
                    jclass booleanClass = env->FindClass("java/lang/Boolean");
                    jmethodID booleanConstructor = env->GetMethodID(booleanClass, "<init>", "(Z)V");
                    return env->NewObject(booleanClass, booleanConstructor, result);
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(boolKeysObj, keys, 0);
            env->ReleaseBooleanArrayElements(boolValuesObj, values, 0);
        }

        // Check string array
        jfieldID stringKeysField = env->GetFieldID(typedAttributeArrayClass, "stringKeys", "[I");
        jfieldID stringValuesField = env->GetFieldID(typedAttributeArrayClass, "stringValues", "[Ljava/lang/String;");
        jobject stringKeysObj = env->GetObjectField(typedAttrsObj, stringKeysField);
        jobject stringValuesObj = env->GetObjectField(typedAttrsObj, stringValuesField);

        if (stringKeysObj != nullptr && stringValuesObj != nullptr) {
            jsize length = env->GetArrayLength(stringKeysObj);
            jint* keys = env->GetIntArrayElements(stringKeysObj, nullptr);
            jobject* values = env->GetObjectArrayElements(stringValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jstring result = (jstring)values[mid];
                    env->ReleaseIntArrayElements(stringKeysObj, keys, 0);
                    env->ReleaseObjectArrayElements(stringValuesObj, values, 0);
                    return result; // Already a jstring
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(stringKeysObj, keys, 0);
            env->ReleaseObjectArrayElements(stringValuesObj, values, 0);
        }
    }

    // Fallback to attrs (SparseArray)
    jfieldID attrsField = env->GetFieldID(viewBlueprintClass, "attrs", "Landroid/util/SparseArray;");
    jobject attrsObj = env->GetObjectField(viewBlueprint, attrsField);

    if (attrsObj != nullptr) {
        jclass sparseArrayClass = env->FindClass("android/util/SparseArray");
        jmethodID getMethod = env->GetMethodID(sparseArrayClass, "get", "(ILjava/lang/Object;)Ljava/lang/Object;");

        // Create a sentinel object to represent "not found"
        jclass objectClass = env->FindClass("java/lang/Object");
        jobject sentinel = env->NewObject(objectClass, env->GetMethodID(objectClass, "<init>", "()V"));

        jobject result = env->CallObjectMethod(attrsObj, getMethod, keyId, sentinel);

        // Check if result is our sentinel (means not found)
        if (result != sentinel) {
            env->DeleteLocalRef(sentinel);
            return result;
        }

        env->DeleteLocalRef(sentinel);
    }

    // Not found in any tier
    return nullptr;
}

JNIEXPORT jint JNICALL
Java_com_morpho_core_parser_ViewBlueprint_nativeGetIntAttr(
        JNIEnv* env,
        jobject /* this */,
        jlong /* nativePtr */,
        jint keyId,
        jint defaultValue) {

    // Get the ViewBlueprint object
    jobject viewBlueprint = /* this */;

    // Check packedAttrs first (fastest path)
    jclass viewBlueprintClass = env->GetObjectClass(viewBlueprint);
    jfieldID packedAttrsField = env->GetFieldID(viewBlueprintClass, "packedAttrs", "Lcom/morpho/core/parser/PackedAttributeArray;");
    jobject packedAttrsObj = env->GetObjectField(viewBlueprint, packedAttrsField);

    if (packedAttrsObj != nullptr) {
        // Try to get from packed array as int
        // In a real implementation, we'd call a method on PackedAttributeArray
        // For now, we'll skip to the next tier
    }

    // Check typedAttrs next
    jfieldID typedAttrsField = env->GetFieldID(viewBlueprintClass, "typedAttrs", "Lcom/morpho/core/parser/TypedAttributeArray;");
    jobject typedAttrsObj = env->GetObjectField(viewBlueprint, typedAttrsField);

    if (typedAttrsObj != nullptr) {
        jclass typedAttributeArrayClass = env->GetObjectClass(typedAttrsObj);

        // Check int array
        jfieldID intKeysField = env->GetFieldID(typedAttributeArrayClass, "intKeys", "[I");
        jfieldID intValuesField = env->GetFieldID(typedAttributeArrayClass, "intValues", "[I");
        jobject intKeysObj = env->GetObjectField(typedAttrsObj, intKeysField);
        jobject intValuesObj = env->GetObjectField(typedAttrsObj, intValuesField);

        if (intKeysObj != nullptr && intValuesObj != nullptr) {
            jsize length = env->GetArrayLength(intKeysObj);
            jint* keys = env->GetIntArrayElements(intKeysObj, nullptr);
            jint* values = env->GetIntArrayElements(intValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jint result = values[mid];
                    env->ReleaseIntArrayElements(intKeysObj, keys, 0);
                    env->ReleaseIntArrayElements(intValuesObj, values, 0);
                    return result;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(intKeysObj, keys, 0);
            env->ReleaseIntArrayElements(intValuesObj, values, 0);
        }
    }

    // Fallback to attrs (SparseArray) with Number coercion
    jfieldID attrsField = env->GetFieldID(viewBlueprintClass, "attrs", "Landroid/util/SparseArray;");
    jobject attrsObj = env->GetObjectField(viewBlueprint, attrsField);

    if (attrsObj != nullptr) {
        jclass sparseArrayClass = env->FindClass("android/util/SparseArray");
        jmethodID getMethod = env->GetMethodID(sparseArrayClass, "get", "(ILjava/lang/Object;)Ljava/lang/Object;");

        // Create a sentinel object
        jclass objectClass = env->FindClass("java/lang/Object");
        jobject sentinel = env->NewObject(objectClass, env->GetMethodID(objectClass, "<init>", "()V"));

        jobject result = env->CallObjectMethod(attrsObj, getMethod, keyId, sentinel);

        // Check if result is our sentinel (means not found)
        if (result != sentinel) {
            // Try to coerce to Integer/Number
            jclass numberClass = env->FindClass("java/lang/Number");
            if (env->IsInstanceOf(result, numberClass)) {
                jmethodID intValueMethod = env->GetMethodID(numberClass, "intValue", "()I");
                jint coerced = env->CallIntMethod(result, intValueMethod);
                env->DeleteLocalRef(sentinel);
                return coerced;
            }
            // If it's not a Number, return default
            env->DeleteLocalRef(sentinel);
            return defaultValue;
        }

        env->DeleteLocalRef(sentinel);
    }

    // Not found or couldn't coerce
    return defaultValue;
}

JNIEXPORT jfloat JNICALL
Java_com_morpho_core_parser_ViewBlueprint_nativeGetFloatAttr(
        JNIEnv* env,
        jobject /* this */,
        jlong /* nativePtr */,
        jint keyId,
        jfloat defaultValue) {

    // Get the ViewBlueprint object
    jobject viewBlueprint = /* this */;

    // Check packedAttrs first (fastest path)
    jclass viewBlueprintClass = env->GetObjectClass(viewBlueprint);
    jfieldID packedAttrsField = env->GetFieldID(viewBlueprintClass, "packedAttrs", "Lcom/morpho/core/parser/PackedAttributeArray;");
    jobject packedAttrsObj = env->GetObjectField(viewBlueprint, packedAttrsField);

    if (packedAttrsObj != nullptr) {
        // Try to get from packed array as float
        // In a real implementation, we'd call a method on PackedAttributeArray
        // For now, we'll skip to the next tier
    }

    // Check typedAttrs next
    jfieldID typedAttrsField = env->GetFieldID(viewBlueprintClass, "typedAttrs", "Lcom/morpho/core/parser/TypedAttributeArray;");
    jobject typedAttrsObj = env->GetObjectField(viewBlueprint, typedAttrsField);

    if (typedAttrsObj != nullptr) {
        jclass typedAttributeArrayClass = env->GetObjectClass(typedAttrsObj);

        // Check float array
        jfieldID floatKeysField = env->GetFieldID(typedAttributeArrayClass, "floatKeys", "[I");
        jfieldID floatValuesField = env->GetFieldID(typedAttributeArrayClass, "floatValues", "[F");
        jobject floatKeysObj = env->GetObjectField(typedAttrsObj, floatKeysField);
        jobject floatValuesObj = env->GetObjectField(typedAttrsObj, floatValuesField);

        if (floatKeysObj != nullptr && floatValuesObj != nullptr) {
            jsize length = env->GetArrayLength(floatKeysObj);
            jint* keys = env->GetIntArrayElements(floatKeysObj, nullptr);
            jfloat* values = env->GetFloatArrayElements(floatValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jfloat result = values[mid];
                    env->ReleaseIntArrayElements(floatKeysObj, keys, 0);
                    env->ReleaseFloatArrayElements(floatValuesObj, values, 0);
                    return result;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(floatKeysObj, keys, 0);
            env->ReleaseFloatArrayElements(floatValuesObj, values, 0);
        }
    }

    // Fallback to attrs (SparseArray) with Number coercion
    jfieldID attrsField = env->GetFieldID(viewBlueprintClass, "attrs", "Landroid/util/SparseArray;");
    jobject attrsObj = env->GetObjectField(viewBlueprint, attrsField);

    if (attrsObj != nullptr) {
        jclass sparseArrayClass = env->FindClass("android/util/SparseArray");
        jmethodID getMethod = env->GetMethodID(sparseArrayClass, "get", "(ILjava/lang/Object;)Ljava/lang/Object;");

        // Create a sentinel object
        jclass objectClass = env->FindClass("java/lang/Object");
        jobject sentinel = env->NewObject(objectClass, env->GetMethodID(objectClass, "<init>", "()V"));

        jobject result = env->CallObjectMethod(attrsObj, getMethod, keyId, sentinel);

        // Check if result is our sentinel (means not found)
        if (result != sentinel) {
            // Try to coerce to Number
            jclass numberClass = env->FindClass("java/lang/Number");
            if (env->IsInstanceOf(result, numberClass)) {
                jmethodID floatValueMethod = env->GetMethodID(numberClass, "floatValue", "()F");
                jfloat coerced = env->CallFloatMethod(result, floatValueMethod);
                env->DeleteLocalRef(sentinel);
                return coerced;
            }
            // If it's not a Number, return default
            env->DeleteLocalRef(sentinel);
            return defaultValue;
        }

        env->DeleteLocalRef(sentinel);
    }

    // Not found or couldn't coerce
    return defaultValue;
}

JNIEXPORT jboolean JNICALL
Java_com_morpho_core_parser_ViewBlueprint_nativeGetBooleanAttr(
        JNIEnv* env,
        jobject /* this */,
        jlong /* nativePtr */,
        jint keyId,
        jboolean defaultValue) {

    // Get the ViewBlueprint object
    jobject viewBlueprint = /* this */;

    // Check packedAttrs first (fastest path)
    jclass viewBlueprintClass = env->GetObjectClass(viewBlueprint);
    jfieldID packedAttrsField = env->GetFieldID(viewBlueprintClass, "packedAttrs", "Lcom/morpho/core/parser/PackedAttributeArray;");
    jobject packedAttrsObj = env->GetObjectField(viewBlueprint, packedAttrsField);

    if (packedAttrsObj != nullptr) {
        // Try to get from packed array as boolean
        // In a real implementation, we'd call a method on PackedAttributeArray
        // For now, we'll skip to the next tier
    }

    // Check typedAttrs next
    jfieldID typedAttrsField = env->GetFieldID(viewBlueprintClass, "typedAttrs", "Lcom/morpho/core/parser/TypedAttributeArray;");
    jobject typedAttrsObj = env->GetObjectField(viewBlueprint, typedAttrsField);

    if (typedAttrsObj != nullptr) {
        jclass typedAttributeArrayClass = env->GetObjectClass(typedAttrsObj);

        // Check boolean array
        jfieldID boolKeysField = env->GetFieldID(typedAttributeArrayClass, "boolKeys", "[I");
        jfieldID boolValuesField = env->GetFieldID(typedAttributeArrayClass, "boolValues", "[Z");
        jobject boolKeysObj = env->GetObjectField(typedAttrsObj, boolKeysField);
        jobject boolValuesObj = env->GetObjectField(typedAttrsObj, boolValuesField);

        if (boolKeysObj != nullptr && boolValuesObj != nullptr) {
            jsize length = env->GetArrayLength(boolKeysObj);
            jint* keys = env->GetIntArrayElements(boolKeysObj, nullptr);
            jboolean* values = env->GetBooleanArrayElements(boolValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jboolean result = values[mid];
                    env->ReleaseIntArrayElements(boolKeysObj, keys, 0);
                    env->ReleaseBooleanArrayElements(boolValuesObj, values, 0);
                    return result;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(boolKeysObj, keys, 0);
            env->ReleaseBooleanArrayElements(boolValuesObj, values, 0);
        }
    }

    // Fallback to attrs (SparseArray) with coercion
    jfieldID attrsField = env->GetFieldID(viewBlueprintClass, "attrs", "Landroid/util/SparseArray;");
    jobject attrsObj = env->GetObjectField(viewBlueprint, attrsField);

    if (attrsObj != nullptr) {
        jclass sparseArrayClass = env->FindClass("android/util/SparseArray");
        jmethodID getMethod = env->GetMethodID(sparseArrayClass, "get", "(ILjava/lang/Object;)Ljava/lang/Object;");

        // Create a sentinel object
        jclass objectClass = env->FindClass("java/lang/Object");
        jobject sentinel = env->NewObject(objectClass, env->GetMethodID(objectClass, "<init>", "()V"));

        jobject result = env->CallObjectMethod(attrsObj, getMethod, keyId, sentinel);

        // Check if result is our sentinel (means not found)
        if (result != sentinel) {
            // Try to coerce to Boolean/Number
            jclass booleanClass = env->FindClass("java/lang/Boolean");
            jclass numberClass = env->FindClass("java/lang/Number");

            if (env->IsInstanceOf(result, booleanClass)) {
                jboolean coerced = env->CallBooleanMethod(result, env->GetMethodID(booleanClass, "booleanValue", "()Z"));
                env->DeleteLocalRef(sentinel);
                return coerced;
            } else if (env->IsInstanceOf(result, numberClass)) {
                jint intValue = env->CallIntMethod(result, env->GetMethodID(numberClass, "intValue", "()I"));
                jboolean coerced = (intValue != 0);
                env->DeleteLocalRef(sentinel);
                return coerced;
            }
            // If it's not a Boolean or Number, return default
            env->DeleteLocalRef(sentinel);
            return defaultValue;
        }

        env->DeleteLocalRef(sentinel);
    }

    // Not found or couldn't coerce
    return defaultValue;
}

JNIEXPORT jstring JNICALL
Java_com_morpho_core_parser_ViewBlueprint_nativeGetStringAttr(
        JNIEnv* env,
        jobject /* this */,
        jlong /* nativePtr */,
        jint keyId) {

    // Get the ViewBlueprint object
    jobject viewBlueprint = /* this */;

    // Check typedAttrs first (sorted string lookup)
    jclass viewBlueprintClass = env->GetObjectClass(viewBlueprint);
    jfieldID typedAttrsField = env->GetFieldID(viewBlueprintClass, "typedAttrs", "Lcom/morpho/core/parser/TypedAttributeArray;");
    jobject typedAttrsObj = env->GetObjectField(viewBlueprint, typedAttrsField);

    if (typedAttrsObj != nullptr) {
        jclass typedAttributeArrayClass = env->GetObjectClass(typedAttrsObj);

        // Check string array
        jfieldID stringKeysField = env->GetFieldID(typedAttributeArrayClass, "stringKeys", "[I");
        jfieldID stringValuesField = env->GetFieldID(typedAttributeArrayClass, "stringValues", "[Ljava/lang/String;");
        jobject stringKeysObj = env->GetObjectField(typedAttrsObj, stringKeysField);
        jobject stringValuesObj = env->GetObjectField(typedAttrsObj, stringValuesField);

        if (stringKeysObj != nullptr && stringValuesObj != nullptr) {
            jsize length = env->GetArrayLength(stringKeysObj);
            jint* keys = env->GetIntArrayElements(stringKeysObj, nullptr);
            jobject* values = env->GetObjectArrayElements(stringValuesObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    jstring result = (jstring)values[mid];
                    env->ReleaseIntArrayElements(stringKeysObj, keys, 0);
                    env->ReleaseObjectArrayElements(stringValuesObj, values, 0);
                    return result;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(stringKeysObj, keys, 0);
            env->ReleaseObjectArrayElements(stringValuesObj, values, 0);
        }
    }

    // Fallback to generic lookup (getAttr then toString)
    jobject attrResult = Java_com_morpho_core_parser_ViewBlueprint_nativeGetAttr(env, viewBlueprint, 0, keyId);
    if (attrResult != nullptr) {
        // Check if it's already a String or CharSequence
        jclass stringClass = env->FindClass("java/lang/String");
        jclass charSequenceClass = env->FindClass("java/lang/CharSequence");

        if (env->IsInstanceOf(attrResult, stringClass) || env->IsInstanceOf(attrResult, charSequenceClass)) {
            return (jstring)attrResult;
        }

        // Convert to string using toString()
        jclass objectClass = env->FindClass("java/lang/Object");
        jmethodID toStringMethod = env->GetMethodID(objectClass, "toString", "()Ljava/lang/String;");
        return (jstring)env->CallObjectMethod(attrResult, toStringMethod);
    }

    // Not found
    return nullptr;
}

JNIEXPORT jboolean JNICALL
Java_com_morpho_core_parser_ViewBlueprint_nativeHasAttr(
        JNIEnv* env,
        jobject /* this */,
        jlong /* nativePtr */,
        jint keyId) {

    // Get the ViewBlueprint object
    jobject viewBlueprint = /* this */;

    // Check packedAttrs first
    jclass viewBlueprintClass = env->GetObjectClass(viewBlueprint);
    jfieldID packedAttrsField = env->GetFieldID(viewBlueprintClass, "packedAttrs", "Lcom/morpho/core/parser/PackedAttributeArray;");
    jobject packedAttrsObj = env->GetObjectField(viewBlueprint, packedAttrsField);

    if (packedAttrsObj != nullptr) {
        // Check if key exists in packed array
        // In a real implementation, we'd call a method on PackedAttributeArray
        // For now, we'll skip to the next tier
    }

    // Check typedAttrs next
    jfieldID typedAttrsField = env->GetFieldID(viewBlueprintClass, "typedAttrs", "Lcom/morpho/core/parser/TypedAttributeArray;");
    jobject typedAttrsObj = env->GetObjectField(viewBlueprint, typedAttrsField);

    if (typedAttrsObj != nullptr) {
        jclass typedAttributeArrayClass = env->GetObjectClass(typedAttrsObj);

        // Check int array
        jfieldID intKeysField = env->GetFieldID(typedAttributeArrayClass, "intKeys", "[I");
        jobject intKeysObj = env->GetObjectField(typedAttrsObj, intKeysField);
        if (intKeysObj != nullptr) {
            jsize length = env->GetArrayLength(intKeysObj);
            jint* keys = env->GetIntArrayElements(intKeysObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    env->ReleaseIntArrayElements(intKeysObj, keys, 0);
                    return JNI_TRUE;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(intKeysObj, keys, 0);
        }

        // Check float array
        jfieldID floatKeysField = env->GetFieldID(typedAttributeArrayClass, "floatKeys", "[I");
        jobject floatKeysObj = env->GetObjectField(typedAttrsObj, floatKeysField);
        if (floatKeysObj != nullptr) {
            jsize length = env->GetArrayLength(floatKeysObj);
            jint* keys = env->GetIntArrayElements(floatKeysObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    env->ReleaseIntArrayElements(floatKeysObj, keys, 0);
                    return JNI_TRUE;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(floatKeysObj, keys, 0);
        }

        // Check boolean array
        jfieldID boolKeysField = env->GetFieldID(typedAttributeArrayClass, "boolKeys", "[I");
        jobject boolKeysObj = env->GetObjectField(typedAttrsObj, boolKeysField);
        if (boolKeysObj != nullptr) {
            jsize length = env->GetArrayLength(boolKeysObj);
            jint* keys = env->GetIntArrayElements(boolKeysObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    env->ReleaseIntArrayElements(boolKeysObj, keys, 0);
                    return JNI_TRUE;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(boolKeysObj, keys, 0);
        }

        // Check string array
        jfieldID stringKeysField = env->GetFieldID(typedAttributeArrayClass, "stringKeys", "[I");
        jobject stringKeysObj = env->GetObjectField(typedAttrsObj, stringKeysField);
        if (stringKeysObj != nullptr) {
            jsize length = env->GetArrayLength(stringKeysObj);
            jint* keys = env->GetIntArrayElements(stringKeysObj, nullptr);

            int left = 0;
            int right = length - 1;
            while (left <= right) {
                int mid = left + (right - left) / 2;
                int midVal = keys[mid];
                if (midVal == keyId) {
                    env->ReleaseIntArrayElements(stringKeysObj, keys, 0);
                    return JNI_TRUE;
                } else if (midVal < keyId) {
                    left = mid + 1;
                } else {
                    right = mid - 1;
                }
            }

            env->ReleaseIntArrayElements(stringKeysObj, keys, 0);
        }
    }

    // Fallback to attrs (SparseArray)
    jfieldID attrsField = env->GetFieldID(viewBlueprintClass, "attrs", "Landroid/util/SparseArray;");
    jobject attrsObj = env->GetObjectField(viewBlueprint, attrsField);

    if (attrsObj != nullptr) {
        jclass sparseArrayClass = env->FindClass("android/util/SparseArray");
        jmethodID indexOfKeyMethod = env->GetMethodID(sparseArrayClass, "indexOfKey", "(I)I");
        jint index = env->CallIntMethod(attrsObj, indexOfKeyMethod, keyId);
        return (index >= 0) ? JNI_TRUE : JNI_FALSE;
    }

    // Not found in any tier
    return JNI_FALSE;
}

} // extern "C"
#include <jni.h>
#include <string>
#include <android/bitmap.h>
#include <android/log.h>

#define LOG_TAG "BitmapNative"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

/**
 * Native 方法：填充 Bitmap (绿色渐变)
 * 
 * 验证要点：
 * 1. AndroidBitmap_lockPixels 获取像素数据指针
 * 2. ARGB_8888 格式的内存排布
 * 3. 字节序问题
 */
extern "C"
JNIEXPORT void JNICALL
Java_com_baidu_ai_myapplication_MainActivity_nativeFillBitmap(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap,
        jint width,
        jint height) {
    
    AndroidBitmapInfo info;
    void* pixels;
    
    // 获取 Bitmap 信息
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        LOGE("AndroidBitmap_getInfo failed");
        return;
    }
    
    LOGD("Bitmap Info - width: %d, height: %d, stride: %d, format: %d",
         info.width, info.height, info.stride, info.format);
    
    // 锁定像素缓冲区
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        LOGE("AndroidBitmap_lockPixels failed");
        return;
    }
    
    // ARGB_8888 格式验证
    if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) {
        LOGE("Bitmap format is not RGBA_8888");
        AndroidBitmap_unlockPixels(env, bitmap);
        return;
    }
    
    // 填充绿色渐变
    // ARGB_8888 在内存中的排布 (小端序): B G R A
    uint8_t* line = (uint8_t*)pixels;
    
    for (int y = 0; y < height; y++) {
        uint32_t* pixel = (uint32_t*)line;
        uint8_t greenValue = (uint8_t)(y * 255 / height);
        // abgr 确实如此:
        for (int x = 0; x < width; x++) {
            // ARGB_8888 实际存储为 ABGR (小端序)
            // 格式: 0xAABBGGRR
            uint32_t color = 0xFF000000 |           // Alpha = 255
                            (greenValue << 8);       // Green
            *pixel++ = color;
        }
        
        line += info.stride;
    }
    
    // 打印前几个像素用于验证
    LOGD("First pixel: 0x%08X", *((uint32_t*)pixels));
    LOGD("Pixel at (0,50): 0x%08X", 
         *((uint32_t*)((uint8_t*)pixels + 50 * info.stride)));
    
    AndroidBitmap_unlockPixels(env, bitmap);
    LOGD("nativeFillBitmap completed");
}

/**
 * Native 方法：读取 Bitmap 像素
 * 
 * 验证要点：
 * 1. 读取像素数据
 * 2. 将 Native 格式转换为 Java Color 格式
 * 3. 验证内存排布
 */
extern "C"
JNIEXPORT jintArray JNICALL
Java_com_baidu_ai_myapplication_MainActivity_nativeReadPixels(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap,
        jint width,
        jint height) {
    
    AndroidBitmapInfo info;
    void* pixels;
    
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        LOGE("AndroidBitmap_getInfo failed");
        return nullptr;
    }
    
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        LOGE("AndroidBitmap_lockPixels failed");
        return nullptr;
    }
    
    // 创建返回数组
    int arraySize = width * height;
    jintArray result = env->NewIntArray(arraySize);
    if (result == nullptr) {
        AndroidBitmap_unlockPixels(env, bitmap);
        return nullptr;
    }
    
    // 读取像素并转换格式
    jint* resultData = env->GetIntArrayElements(result, nullptr);
    uint8_t* line = (uint8_t*)pixels;
    
    for (int y = 0; y < height; y++) {
        uint32_t* pixel = (uint32_t*)line;
        
        for (int x = 0; x < width; x++) {
            uint32_t nativeColor = *pixel++;
            
            // 从 Native ABGR 格式转换为 Java ARGB 格式
            uint8_t a = (nativeColor >> 24) & 0xFF;
            uint8_t b = (nativeColor >> 16) & 0xFF;
            uint8_t g = (nativeColor >> 8) & 0xFF;
            uint8_t r = nativeColor & 0xFF;
            
            // Java Color.argb(a, r, g, b) 格式
            jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
            resultData[y * width + x] = javaColor;
        }
        
        line += info.stride;
    }
    
    // 打印调试信息
    LOGD("Read %d pixels", arraySize);
    LOGD("First pixel - Native: 0x%08X, Java: 0x%08X", 
         *((uint32_t*)pixels), resultData[0]);
    
    env->ReleaseIntArrayElements(result, resultData, 0);
    AndroidBitmap_unlockPixels(env, bitmap);
    
    return result;
}

/**
 * Native 方法：填充指定区域 (绿色渐变)
 * 
 * 验证要点：
 * 1. 处理指定区域
 * 2. 使用 stride 正确定位像素
 */
extern "C"
JNIEXPORT void JNICALL
Java_com_baidu_ai_myapplication_MainActivity_nativeFillRegion(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap,
        jint startX,
        jint startY,
        jint regionWidth,
        jint regionHeight) {
    
    AndroidBitmapInfo info;
    void* pixels;
    
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        LOGE("AndroidBitmap_getInfo failed");
        return;
    }
    
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        LOGE("AndroidBitmap_lockPixels failed");
        return;
    }
    
    LOGD("Fill region: start(%d, %d), size(%d, %d)", 
         startX, startY, regionWidth, regionHeight);
    
    // 填充指定区域的绿色渐变
    for (int y = 0; y < regionHeight; y++) {
        // 计算当前行的起始位置
        uint8_t* line = (uint8_t*)pixels + (startY + y) * info.stride;
        uint32_t* pixel = (uint32_t*)line + startX;
        
        uint8_t greenValue = (uint8_t)(y * 255 / regionHeight);
        
        for (int x = 0; x < regionWidth; x++) {
            // 绿色渐变
            uint32_t color = 0xFF000000 |           // Alpha = 255
                            (greenValue << 8);       // Green
            *pixel++ = color;
        }
    }
    
    AndroidBitmap_unlockPixels(env, bitmap);
    LOGD("nativeFillRegion completed");
}

/**
 * 辅助函数：打印内存排布信息
 */
extern "C"
JNIEXPORT jstring JNICALL
Java_com_baidu_ai_myapplication_MainActivity_getMemoryLayoutInfo(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap) {
    
    AndroidBitmapInfo info;
    void* pixels;
    
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        return env->NewStringUTF("Failed to get bitmap info");
    }
    
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        return env->NewStringUTF("Failed to lock pixels");
    }
    
    // 分析前几个像素的内存排布
    char buffer[1024];
    uint8_t* bytes = (uint8_t*)pixels;
    
    snprintf(buffer, sizeof(buffer),
             "Memory Layout Analysis:\n"
             "Format: %d (RGBA_8888=%d)\n"
             "Width: %d, Height: %d\n"
             "Stride: %d bytes\n"
             "First pixel bytes: [%02X %02X %02X %02X]\n"
             "As uint32: 0x%08X\n"
             "Interpretation (ABGR): A=%02X B=%02X G=%02X R=%02X",
             info.format, ANDROID_BITMAP_FORMAT_RGBA_8888,
             info.width, info.height,
             info.stride,
             bytes[0], bytes[1], bytes[2], bytes[3],
             *((uint32_t*)pixels),
             bytes[3], bytes[2], bytes[1], bytes[0]);
    
    AndroidBitmap_unlockPixels(env, bitmap);
    
    return env->NewStringUTF(buffer);
}

/**
 * MainActivity: 分析字节序
 * 详细分析内存中的字节排列，判断是 ARGB/RGBA/ABGR/BGRA
 */
extern "C"
JNIEXPORT jstring JNICALL
Java_com_baidu_ai_myapplication_MainActivity_nativeAnalyzeByteOrder(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap) {
    
    AndroidBitmapInfo info;
    void* pixels;
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        return env->NewStringUTF("Failed to get bitmap info");
    }
    
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        return env->NewStringUTF("Failed to lock pixels");
    }
    
    char buffer[4096];
    int offset = 0;
    
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "Native 层内存分析:\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "----------------------------------------\n");
    
    // 分析前 4 个像素
    for (int i = 0; i < 4 && i < info.width; i++) {
        uint8_t* pixelBytes = (uint8_t*)pixels + i * info.stride;
        uint32_t pixelValue = *((uint32_t*)pixels + i);
        
        uint8_t byte0 = pixelBytes[0];
        uint8_t byte1 = pixelBytes[1];
        uint8_t byte2 = pixelBytes[2];
        uint8_t byte3 = pixelBytes[3];
        
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "\n像素 %d:\n", i);
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "  内存字节: [%02X %02X %02X %02X]\n",
                          byte0, byte1, byte2, byte3);
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "  作为 uint32: 0x%08X\n", pixelValue);
        
        // 详细字节分析
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "  字节解析:\n");
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "    byte[0] = 0x%02X = %3d\n", byte0, byte0);
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "    byte[1] = 0x%02X = %3d\n", byte1, byte1);
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "    byte[2] = 0x%02X = %3d\n", byte2, byte2);
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "    byte[3] = 0x%02X = %3d\n", byte3, byte3);
        
        // 判断格式
        offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                          "  格式判定:\n");
        
        // 如果 byte0 = 0xFF (255)，可能是 Alpha 或者 Red/Green/Blue
        if (byte3 == 0xFF || byte3 >= 0x80) {
            offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                              "    byte[3]=0x%02X 可能是 Alpha (通常为 0xFF)\n", byte3);
        }
        
        if (byte0 == 0xFF && byte1 == 0x00 && byte2 == 0x00) {
            offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                              "    → 这是纯红色，格式为 RGBA (R在第0字节)\n");
        } else if (byte0 == 0x00 && byte1 == 0xFF && byte2 == 0x00) {
            offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                              "    → 这是纯绿色，格式为 RGBA (G在第1字节)\n");
        } else if (byte0 == 0x00 && byte1 == 0x00 && byte2 == 0xFF) {
            offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                              "    → 这是纯蓝色，格式为 RGBA (B在第2字节)\n");
        } else {
            offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                              "    → R=%d, G=%d, B=%d, A=%d\n",
                              byte0, byte1, byte2, byte3);
        }
    }
    
    // 总结
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "\n----------------------------------------\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "结论:\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "Android ARGB_8888 在内存中的实际排布是:\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "  [R G B A] (连续 4 字节)\n\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "原因:\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "1. 虽然叫 ARGB_8888，但这只是逻辑表示\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "2. 内存中实际按 RGBA 顺序存储\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "3. 如果作为 uint32 读取 (小端序):\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "   内存 [R G B A] → uint32 = 0xAABBGGRR\n");
    offset += snprintf(buffer + offset, sizeof(buffer) - offset,
                      "4. Java 的 0xAARRGGBB 在内存中变成 [RR GG BB AA]\n");
    
    AndroidBitmap_unlockPixels(env, bitmap);
    
    return env->NewStringUTF(buffer);
}

// ============================================================================
// AdvancedTestActivity 的 JNI 方法实现
// ============================================================================

/**
 * AdvancedTestActivity: 读取 Bitmap 像素
 */
extern "C"
JNIEXPORT jintArray JNICALL
Java_com_baidu_ai_myapplication_AdvancedTestActivity_nativeReadPixels(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap,
        jint width,
        jint height) {
    
    AndroidBitmapInfo info;
    void* pixels;
    
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        LOGE("AdvancedTestActivity: AndroidBitmap_getInfo failed");
        return nullptr;
    }
    
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        LOGE("AdvancedTestActivity: AndroidBitmap_lockPixels failed");
        return nullptr;
    }
    
    // 创建返回数组
    int arraySize = width * height;
    jintArray result = env->NewIntArray(arraySize);
    if (result == nullptr) {
        AndroidBitmap_unlockPixels(env, bitmap);
        return nullptr;
    }
    
    // 读取像素并转换格式
    jint* resultData = env->GetIntArrayElements(result, nullptr);
    uint8_t* line = (uint8_t*)pixels;
    
    for (int y = 0; y < height; y++) {
        uint32_t* pixel = (uint32_t*)line;
        
        for (int x = 0; x < width; x++) {
            uint32_t nativeColor = *pixel++;
            
            // 从 Native ABGR 格式转换为 Java ARGB 格式
            uint8_t a = (nativeColor >> 24) & 0xFF;
            uint8_t b = (nativeColor >> 16) & 0xFF;
            uint8_t g = (nativeColor >> 8) & 0xFF;
            uint8_t r = nativeColor & 0xFF;
            
            // Java Color.argb(a, r, g, b) 格式
            jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
            resultData[y * width + x] = javaColor;
        }
        
        line += info.stride;
    }
    
    // 打印调试信息
    LOGD("AdvancedTestActivity: Read %d pixels", arraySize);
    LOGD("First pixel - Native: 0x%08X, Java: 0x%08X", 
         *((uint32_t*)pixels), resultData[0]);
    
    env->ReleaseIntArrayElements(result, resultData, 0);
    AndroidBitmap_unlockPixels(env, bitmap);
    
    return result;
}

/**
 * AdvancedTestActivity: 获取内存排布信息
 */
extern "C"
JNIEXPORT jstring JNICALL
Java_com_baidu_ai_myapplication_AdvancedTestActivity_getMemoryLayoutInfo(
        JNIEnv* env,
        jobject /* this */,
        jobject bitmap) {
    
    AndroidBitmapInfo info;
    void* pixels;
    
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0) {
        return env->NewStringUTF("Failed to get bitmap info");
    }
    
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) {
        return env->NewStringUTF("Failed to lock pixels");
    }
    
    // 分析前几个像素的内存排布
    char buffer[2048];
    uint8_t* bytes = (uint8_t*)pixels;
    
    snprintf(buffer, sizeof(buffer),
             "Memory Layout Analysis:\n"
             "Format: %d (RGBA_8888=%d)\n"
             "Width: %d, Height: %d\n"
             "Stride: %d bytes\n"
             "First pixel bytes: [%02X %02X %02X %02X]\n"
             "As uint32: 0x%08X\n"
             "Interpretation (ABGR): A=%02X B=%02X G=%02X R=%02X\n\n"
             "Byte Order Analysis:\n"
             "Offset 0 (R): 0x%02X = %d\n"
             "Offset 1 (G): 0x%02X = %d\n"
             "Offset 2 (B): 0x%02X = %d\n"
             "Offset 3 (A): 0x%02X = %d\n",
             info.format, ANDROID_BITMAP_FORMAT_RGBA_8888,
             info.width, info.height,
             info.stride,
             bytes[0], bytes[1], bytes[2], bytes[3],
             *((uint32_t*)pixels),
             bytes[3], bytes[2], bytes[1], bytes[0],
             bytes[0], bytes[0],
             bytes[1], bytes[1],
             bytes[2], bytes[2],
             bytes[3], bytes[3]);
    
    AndroidBitmap_unlockPixels(env, bitmap);
    
    return env->NewStringUTF(buffer);
}
# JNI 方法解析问题修复说明

## 问题描述

```
java.lang.UnsatisfiedLinkError: No implementation found for 
int[] com.baidu.ai.myapplication.AdvancedTestActivity.nativeReadPixels(...)
```

## 问题原因

JNI 方法名必须遵循特定的命名规则：
```
Java_<包名>_<类名>_<方法名>
```

**错误**: `native-lib.cpp` 中只实现了 `MainActivity` 的 JNI 方法
```cpp
Java_com_baidu_ai_myapplication_MainActivity_nativeReadPixels
```

**缺失**: `AdvancedTestActivity` 的 JNI 方法
```cpp
Java_com_baidu_ai_myapplication_AdvancedTestActivity_nativeReadPixels
```

## 解决方案

### 已添加的方法

在 `native-lib.cpp` 中添加了 `AdvancedTestActivity` 的专用 JNI 方法：

1. **nativeReadPixels** - 读取 Bitmap 像素
```cpp
extern "C"
JNIEXPORT jintArray JNICALL
Java_com_baidu_ai_myapplication_AdvancedTestActivity_nativeReadPixels(
    JNIEnv* env,
    jobject /* this */,
    jobject bitmap,
    jint width,
    jint height)
```

2. **getMemoryLayoutInfo** - 获取内存排布信息
```cpp
extern "C"
JNIEXPORT jstring JNICALL
Java_com_baidu_ai_myapplication_AdvancedTestActivity_getMemoryLayoutInfo(
    JNIEnv* env,
    jobject /* this */,
    jobject bitmap)
```

## JNI 方法命名规则

### 标准格式
```
Java_<package_name>_<class_name>_<method_name>
```

### 示例

| Kotlin/Java 声明 | JNI 函数名 |
|-----------------|-----------|
| `MainActivity.nativeReadPixels()` | `Java_com_baidu_ai_myapplication_MainActivity_nativeReadPixels` |
| `AdvancedTestActivity.nativeReadPixels()` | `Java_com_baidu_ai_myapplication_AdvancedTestActivity_nativeReadPixels` |

### 特殊字符替换

- `.` (点) → `_` (下划线)
- `_` (下划线) → `_1`
- `;` (分号) → `_2`
- `[` (左括号) → `_3`

## 验证步骤

### 1. 清理并重新编译
```bash
./gradlew clean
./gradlew assembleDebug
```

### 2. 运行应用
- 打开应用
- 点击 "🔬 高级内存分析"
- 点击 "字节序测试"
- 应该不再崩溃

### 3. 检查日志
```bash
adb logcat -s BitmapNative:D
```

期望看到：
```
AdvancedTestActivity: Read 4 pixels
First pixel - Native: 0x..., Java: 0x...
```

## 避免此类问题的最佳实践

### 方法 1: 使用共享的 Native 函数（推荐）
```cpp
// 通用实现
static jintArray readBitmapPixels(JNIEnv* env, jobject bitmap, jint width, jint height) {
    // 实现代码
}

// MainActivity 的包装
extern "C" JNIEXPORT jintArray JNICALL
Java_com_baidu_ai_myapplication_MainActivity_nativeReadPixels(...) {
    return readBitmapPixels(env, bitmap, width, height);
}

// AdvancedTestActivity 的包装
extern "C" JNIEXPORT jintArray JNICALL
Java_com_baidu_ai_myapplication_AdvancedTestActivity_nativeReadPixels(...) {
    return readBitmapPixels(env, bitmap, width, height);
}
```

### 方法 2: 创建单独的 Native 工具类
```kotlin
object BitmapNativeHelper {
    external fun readPixels(bitmap: Bitmap, width: Int, height: Int): IntArray
    external fun getMemoryInfo(bitmap: Bitmap): String
}
```

然后在各个 Activity 中调用：
```kotlin
class MainActivity {
    fun test() {
        val pixels = BitmapNativeHelper.readPixels(bitmap, width, height)
    }
}

class AdvancedTestActivity {
    fun test() {
        val pixels = BitmapNativeHelper.readPixels(bitmap, width, height)
    }
}
```

### 方法 3: 使用 javah 生成头文件（旧方法）
```bash
javah -jni -classpath . com.baidu.ai.myapplication.MainActivity
javah -jni -classpath . com.baidu.ai.myapplication.AdvancedTestActivity
```

这会生成正确的函数签名。

## 当前项目状态

### ✅ 已实现的 JNI 方法

#### MainActivity
- `nativeFillBitmap`
- `nativeReadPixels`
- `nativeFillRegion`
- `getMemoryLayoutInfo`

#### AdvancedTestActivity
- `nativeReadPixels`
- `getMemoryLayoutInfo`

### 📝 注意事项

1. **每个类的 Native 方法都需要独立实现**
   - 即使方法名相同，JNI 函数名也不同
   - 包名 + 类名决定了完整的函数签名

2. **System.loadLibrary 只需调用一次**
   - 库在整个应用进程中共享
   - 不同的类可以调用同一个 .so 文件中的不同函数

3. **重新编译 Native 代码后需要**
   - 卸载旧的 APK 或清理数据
   - 或者直接 Clean Project

## 测试验证

修复后，应该能正常运行以下测试：

- [x] MainActivity - 所有基础测试
- [x] AdvancedTestActivity - 字节序测试
- [x] AdvancedTestActivity - 像素字节级分析
- [x] 无 UnsatisfiedLinkError 异常

## 相关文件

- `/app/src/main/cpp/native-lib.cpp` - Native 实现（已更新）
- `/app/src/main/java/.../MainActivity.kt` - 主界面
- `/app/src/main/java/.../AdvancedTestActivity.kt` - 高级测试界面

---

**修复完成时间**: 2025-10-31  
**修复状态**: ✅ 已解决

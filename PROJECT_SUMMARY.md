# Bitmap 内存排布验证实验 - 项目总结

## 项目概述

这是一个完整的 Android 实验项目，用于验证和理解 Bitmap 在 Java 层和 Native 层的内存排布，特别是 ARGB_8888 格式的像素数据处理。

## 文件结构

```
BitmapMemAny/
├── EXPERIMENT_README.md          # 实验说明文档
├── USER_GUIDE.md                 # 详细使用指南
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml           # 应用配置（包含权限）
│   │   ├── java/com/baidu/ai/myapplication/
│   │   │   ├── MainActivity.kt           # 主界面 - 基础测试
│   │   │   ├── AdvancedTestActivity.kt   # 高级分析界面
│   │   │   └── BitmapMemoryAnalyzer.kt   # 内存分析工具类
│   │   ├── cpp/
│   │   │   ├── native-lib.cpp            # Native 实现
│   │   │   └── CMakeLists.txt            # CMake 配置
│   │   └── res/
│   │       └── layout/
│   │           ├── activity_main.xml              # 主界面布局
│   │           └── activity_advanced_test.xml     # 高级界面布局
│   └── build.gradle.kts
└── README.md
```

## 核心功能

### 1. MainActivity（基础测试）

#### ✅ Java 层操作测试
- 使用 `Bitmap.setPixel()` / `getPixel()`
- 创建彩色条纹图案（6种颜色）
- 验证 Java 层的 ARGB 颜色表示
- 输出详细的像素值日志

#### ✅ Native 层操作测试
- 使用 `AndroidBitmap_lockPixels()` 直接访问内存
- 绘制绿色渐变图案
- 实现 Native 读取像素功能
- 验证字节序转换（ARGB ↔ ABGR）

#### ✅ copyFromBuffer 测试
- 创建 `ByteBuffer` 填充黑白棋盘格
- 使用 `copyPixelsFromBuffer()` 导入
- 使用 `copyPixelsToBuffer()` 导出验证
- 验证字节序和数据对齐

#### ✅ 对比测试
- 左侧：Java 红色渐变
- 中间：Native 绿色渐变
- 右侧：Buffer 蓝色渐变
- 直观对比三种方式

#### ✅ 图片保存功能
- 保存为 PNG 格式
- 兼容 Android 10+ 存储限制
- 自动生成时间戳文件名

### 2. AdvancedTestActivity（高级分析）

#### ✅ Bitmap 结构分析
- 显示完整的 Bitmap 信息
- 分析 RowBytes 和内存对齐
- 特定像素的详细分析
- Hex Dump 查看原始数据

#### ✅ 字节序测试
- 设置特定 ARGB 值
- 对比 Java / Buffer / Native 表示
- 详细的字节级分析
- 验证小端序转换

#### ✅ Buffer 往返测试
- 创建彩色块测试图案
- Buffer 导出导入循环
- 像素级差异检测
- 数据完整性验证

#### ✅ 渐变测试
- 256x256 彩色渐变
- 关键点采样验证
- RGB 三通道独立渐变

#### ✅ 像素字节级分析
- 设置特殊值（如 0x11223344）
- 多层次数据对比
- Native 内存排布报告

### 3. BitmapMemoryAnalyzer（工具类）

#### 提供的工具函数
- `analyzeBitmapInfo()` - 分析 Bitmap 基本信息
- `analyzePixel()` - 分析特定像素
- `compareBitmaps()` - 对比两个 Bitmap
- `exportToBuffer()` - 导出并分析 Buffer
- `verifyBufferRoundtrip()` - 验证往返一致性
- `createColorGradientBitmap()` - 创建渐变测试图
- `createColorBlocksBitmap()` - 创建色块测试图
- `hexDumpPixels()` - Hex 格式显示像素

### 4. Native 层实现

#### ✅ 实现的 JNI 方法
```cpp
// 填充 Bitmap（绿色渐变）
nativeFillBitmap(bitmap, width, height)

// 读取 Bitmap 像素（带格式转换）
nativeReadPixels(bitmap, width, height)

// 填充指定区域
nativeFillRegion(bitmap, startX, startY, width, height)

// 获取内存排布信息
getMemoryLayoutInfo(bitmap)
```

#### ✅ 关键技术点
- 正确使用 `AndroidBitmap_lockPixels/unlockPixels`
- 处理 stride 和内存对齐
- ARGB ↔ ABGR 格式转换
- 防止内存泄漏和崩溃

## 实验验证的关键知识点

### 1. ARGB_8888 格式

| 层级 | 格式 | 说明 |
|-----|------|------|
| Java | 0xAARRGGBB | Int 类型，大端序表示 |
| Native (小端) | 0xAABBGGRR | uint32_t，实际内存排布 |
| 内存字节 | [RR GG BB AA] | 连续 4 字节 |

### 2. 字节序转换

**Java → Native**:
```cpp
uint8_t a = (javaColor >> 24) & 0xFF;
uint8_t r = (javaColor >> 16) & 0xFF;
uint8_t g = (javaColor >> 8) & 0xFF;
uint8_t b = javaColor & 0xFF;
uint32_t nativeColor = (a << 24) | (b << 16) | (g << 8) | r;
```

**Native → Java**:
```cpp
uint8_t r = nativeColor & 0xFF;
uint8_t g = (nativeColor >> 8) & 0xFF;
uint8_t b = (nativeColor >> 16) & 0xFF;
uint8_t a = (nativeColor >> 24) & 0xFF;
jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
```

### 3. Stride 处理

```cpp
// ❌ 错误
uint32_t* pixel = (uint32_t*)pixels + y * width + x;

// ✅ 正确
uint8_t* line = (uint8_t*)pixels + y * info.stride;
uint32_t* pixel = (uint32_t*)line + x;
```

**原因**: stride ≥ width × 4，因为内存对齐

### 4. ByteBuffer 操作

```kotlin
val buffer = ByteBuffer.allocateDirect(size)
buffer.order(ByteOrder.nativeOrder())  // ⚠️ 重要！

// 填充像素（RGBA 顺序）
buffer.put(r.toByte())
buffer.put(g.toByte())
buffer.put(b.toByte())
buffer.put(a.toByte())

buffer.rewind()  // ⚠️ 不要忘记！
bitmap.copyPixelsFromBuffer(buffer)
```

## 测试场景

### 基础场景
1. ✅ Java 层像素读写
2. ✅ Native 层像素读写
3. ✅ Buffer 数据传输
4. ✅ 三种方式对比

### 高级场景
1. ✅ 字节序验证
2. ✅ 内存对齐检测
3. ✅ 格式转换验证
4. ✅ 数据完整性测试
5. ✅ 性能对比分析

### 边界情况
1. ✅ 不同尺寸的 Bitmap
2. ✅ 特殊颜色值（0x00000000, 0xFFFFFFFF）
3. ✅ Stride 不等于 width × 4
4. ✅ Buffer 往返一致性

## 使用方法

### 快速开始
1. 在 Android Studio 中打开项目
2. 运行应用
3. 点击各个测试按钮
4. 观察图片和日志输出

### 深入学习
1. 阅读 `EXPERIMENT_README.md` 了解原理
2. 阅读 `USER_GUIDE.md` 学习使用
3. 运行所有测试观察结果
4. 修改代码进行实验

### 扩展实验
1. 尝试其他 Bitmap 格式（RGB_565, ALPHA_8）
2. 实现图像处理算法（灰度、模糊、锐化）
3. 性能测试和优化
4. 添加更多验证场景

## 技术栈

- **语言**: Kotlin + C++
- **NDK**: Android NDK (CMake)
- **API**: 
  - Android Bitmap API
  - AndroidBitmap (JNI)
  - ByteBuffer
- **最低 SDK**: 24 (Android 7.0)
- **目标 SDK**: 36

## 依赖项

```kotlin
dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
}
```

需要的 NDK 库：
- `android` - Android 系统库
- `jnigraphics` - Bitmap 操作
- `log` - 日志输出

## 学习路径

### 初级（1-2小时）
1. 理解 ARGB_8888 格式
2. 运行所有基础测试
3. 观察和理解日志输出
4. 保存并查看生成的图片

### 中级（3-4小时）
1. 深入理解字节序
2. 运行所有高级测试
3. 分析内存排布
4. 理解 Java/Native 差异

### 高级（5+小时）
1. 修改代码添加新功能
2. 实现图像处理算法
3. 性能优化实验
4. 研究其他 Bitmap 格式

## 常见问题

### Q1: 颜色显示不对（红蓝互换）
A: 检查字节序转换，确保理解 ARGB vs ABGR

### Q2: 图像错位或花屏
A: 检查是否正确使用 stride 而非 width × 4

### Q3: Native 层崩溃
A: 确保 lock/unlock 配对，检查数组边界

### Q4: Buffer 数据不匹配
A: 检查 `ByteOrder.nativeOrder()` 和 `buffer.rewind()`

## 关键成果

通过本项目，你将掌握：

1. ✅ **格式理解**: ARGB_8888 的内存表示
2. ✅ **字节序**: 大端序和小端序的区别
3. ✅ **跨层交互**: Java 和 Native 的数据传递
4. ✅ **API 使用**: AndroidBitmap 和 ByteBuffer
5. ✅ **内存管理**: Stride 和内存对齐
6. ✅ **调试技巧**: Hex Dump 和字节级分析

## 后续扩展方向

1. **其他格式**: RGB_565, ALPHA_8, RGBA_F16
2. **图像处理**: 实现各种滤镜和效果
3. **性能优化**: SIMD、多线程、GPU 加速
4. **实际应用**: 相机预览、视频处理
5. **跨平台**: 对比 iOS、Web 的实现

## 参考资料

- [Android Bitmap 官方文档](https://developer.android.com/reference/android/graphics/Bitmap)
- [NDK Bitmap API](https://developer.android.com/ndk/reference/group/bitmap)
- [ByteBuffer 文档](https://developer.android.com/reference/java/nio/ByteBuffer)
- [字节序维基百科](https://en.wikipedia.org/wiki/Endianness)

## 贡献

欢迎提交 Issue 和 PR！

## 许可

本项目仅用于学习和实验目的。

---

**Happy Coding! 🎨📱**

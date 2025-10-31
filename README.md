# Bitmap 内存排布验证实验

<div align="center">

**深入理解 Android Bitmap 在 Java 和 Native 层的内存排布**

[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com)
[![API](https://img.shields.io/badge/API-24%2B-brightgreen.svg)](https://android-arsenal.com/api?level=24)
[![Language](https://img.shields.io/badge/Language-Kotlin%20%7C%20C%2B%2B-blue.svg)](https://kotlinlang.org)

</div>

## 📖 项目简介

这是一个完整的 Android 实验项目，用于**验证和理解 Bitmap 在不同层级的内存排布**，特别是 ARGB_8888 格式的像素数据处理。通过可视化的实验和详细的日志输出，帮助你深入理解：

- 🎨 ARGB_8888 格式的内存表示
- 🔄 Java 和 Native 层的字节序差异
- 📦 ByteBuffer 的正确使用方法
- 🔍 内存对齐和 Stride 的重要性
- 🛠️ AndroidBitmap API 的使用技巧

## ✨ 核心功能

### 基础测试
- **Java 层操作**: 使用 `setPixel/getPixel` 绘制彩色条纹
- **Native 层操作**: 使用 NDK 直接操作内存绘制渐变
- **Buffer 操作**: 使用 `ByteBuffer` 和 `copyFromBuffer` API
- **对比测试**: 三种方式并排对比，直观展示差异
- **字节序验证**: 🔍 通过实验验证内存是 ARGB/RGBA/ABGR 哪种排布

### 高级分析
- **结构分析**: 详细的 Bitmap 信息和内存布局
- **字节序测试**: 对比 Java/Buffer/Native 的字节序
- **往返测试**: 验证数据导出导入的完整性
- **像素分析**: 字节级的像素数据分析

## 🚀 快速开始

### 环境要求
- Android Studio Hedgehog | 2023.1.1+
- Android SDK 24+
- NDK 配置
- CMake 3.22.1+

### 运行步骤
1. 克隆或打开项目
```bash
cd /path/to/BitmapMemAny
```

2. 在 Android Studio 中打开项目

3. 点击 Run 按钮或按 `Shift+F10`

4. 在设备上运行应用，点击各个测试按钮

## 📱 界面截图

### 主界面 - 基础测试
- 测试 Java 层操作 → 彩色条纹
- 测试 Native 层操作 → 绿色渐变
- 测试 copyFromBuffer → 黑白棋盘格
- 对比测试 → 三色渐变
- 保存图片 → 导出 PNG

### 高级分析界面
- Bitmap 结构分析 → 详细信息
- 字节序测试 → Hex 对比
- Buffer 往返测试 → 完整性验证
- 渐变测试 → RGB 渐变
- 字节级分析 → 像素解析

## 🎯 实验要点

### 1. ARGB_8888 格式

| 层级 | 格式 | 示例（红色） |
|-----|------|------------|
| **Java** | `0xAARRGGBB` | `0xFFFF0000` |
| **Native (小端)** | `0xAABBGGRR` | `0xFF0000FF` |
| **内存字节** | `[RR GG BB AA]` | `[FF 00 00 FF]` |

### 2. 关键代码示例

**Java 层操作**:
```kotlin
val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
bitmap.setPixel(0, 0, Color.RED)
val pixel = bitmap.getPixel(0, 0)  // 0xFFFF0000
```

**Native 层操作**:
```cpp
AndroidBitmap_lockPixels(env, bitmap, &pixels);
uint8_t* line = (uint8_t*)pixels + y * info.stride;
uint32_t* pixel = (uint32_t*)line + x;
*pixel = 0xFF0000FF;  // 红色 (ABGR)
AndroidBitmap_unlockPixels(env, bitmap);
```

**Buffer 操作**:
```kotlin
val buffer = ByteBuffer.allocateDirect(width * height * 4)
buffer.order(ByteOrder.nativeOrder())
buffer.put(red.toByte())
buffer.put(green.toByte())
buffer.put(blue.toByte())
buffer.put(alpha.toByte())
buffer.rewind()
bitmap.copyPixelsFromBuffer(buffer)
```

## 📚 文档

- **[README.md](README.md)** - 项目首页（本文档）
- **[BYTE_ORDER_EXPLANATION.md](BYTE_ORDER_EXPLANATION.md)** - ⭐ **字节序判定原理详解**
- **[QUICK_REFERENCE.md](QUICK_REFERENCE.md)** - ⚡ **快速参考手册**
- **[EXPERIMENT_README.md](EXPERIMENT_README.md)** - 实验原理和技术细节
- **[USER_GUIDE.md](USER_GUIDE.md)** - 详细使用指南和问题排查
- **[PROJECT_SUMMARY.md](PROJECT_SUMMARY.md)** - 项目总结和学习路径
- **[TEST_CHECKLIST.md](TEST_CHECKLIST.md)** - 完整测试清单

## 🎓 学习路径

### 初级（1-2小时）
1. ✅ 理解 ARGB_8888 格式
2. ✅ 运行所有基础测试
3. ✅ 观察日志和图片输出

### 中级（3-4小时）
1. ✅ 深入理解字节序
2. ✅ 运行高级分析测试
3. ✅ 分析内存排布差异

### 高级（5+小时）
1. ✅ 修改代码添加功能
2. ✅ 实现图像处理算法
3. ✅ 性能优化实验

## 🔧 技术栈

- **Kotlin**: 主要开发语言
- **C++ (JNI)**: Native 层实现
- **Android NDK**: 原生开发工具
- **CMake**: 构建系统
- **View Binding**: 视图绑定

## 🌟 关键知识点

通过本项目，你将掌握：

1. **格式理解**: ARGB_8888 的内存表示
2. **字节序**: 大端序和小端序的区别
3. **跨层交互**: Java 和 Native 的数据传递
4. **API 使用**: AndroidBitmap 和 ByteBuffer
5. **内存管理**: Stride 和内存对齐
6. **调试技巧**: Hex Dump 和字节级分析

## ⚠️ 常见问题

| 问题 | 原因 | 解决方案 |
|-----|------|---------|
| 颜色显示错误 | 字节序理解错误 | 查看字节序测试 |
| 图像错位 | 未使用 stride | 使用 `y * stride` 而非 `y * width * 4` |
| Native 崩溃 | 未配对 lock/unlock | 检查 `lockPixels/unlockPixels` |
| Buffer 不匹配 | 字节序不一致 | 使用 `ByteOrder.nativeOrder()` |

## 🚀 扩展方向

- [ ] 支持其他格式（RGB_565, ALPHA_8, RGBA_F16）
- [ ] 实现图像处理算法（滤镜、效果）
- [ ] 性能对比测试（Java vs Native vs GPU）
- [ ] 添加单元测试
- [ ] 集成 Benchmark

## 📄 许可

本项目仅用于学习和实验目的。

## 🤝 贡献

欢迎提交 Issue 和 Pull Request！

## 📬 联系

如有问题，欢迎提 Issue。

---

<div align="center">

**⭐ 如果这个项目对你有帮助，请给个 Star！**

Made with ❤️ for Android Developers

</div>

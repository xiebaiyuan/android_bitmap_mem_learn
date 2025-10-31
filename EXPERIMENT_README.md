# Bitmap 内存排布验证实验

## 实验目的

验证 Android Bitmap 在 Java 层和 Native 层的内存排布，特别是 ARGB_8888 格式的像素数据在不同层级的表示和操作。

## 实验内容

### 1. Java 层操作测试
- 使用 `Bitmap.setPixel()` 和 `Bitmap.getPixel()` 进行像素操作
- 创建彩色条纹图案（红、绿、蓝、黄、青、品红）
- 验证 Java 层的颜色表示（ARGB 格式）

### 2. Native 层操作测试
- 使用 NDK 的 `AndroidBitmap_lockPixels()` 访问像素缓冲区
- 在 Native 层绘制绿色渐变图案
- 验证 Native 层的内存排布（ABGR 格式，小端序）
- 实现 Native 读取像素并转换为 Java 格式

### 3. copyFromBuffer 测试
- 使用 `ByteBuffer` 创建像素数据
- 通过 `copyPixelsFromBuffer()` 传输数据到 Bitmap
- 绘制黑白棋盘格图案
- 验证字节序和数据对齐

### 4. 对比测试
- 左侧 1/3：Java 层绘制红色渐变
- 中间 1/3：Native 层绘制绿色渐变
- 右侧 1/3：Buffer 方式绘制蓝色渐变
- 直观对比三种方式的效果

## ARGB_8888 格式说明

### Java 层表示
- 格式：`int` 类型，0xAARRGGBB
- Alpha：最高字节
- Red：次高字节
- Green：次低字节
- Blue：最低字节

示例：红色 = 0xFFFF0000

### Native 层表示（小端序）
- 内存排布：R G B A（连续 4 字节）
- 作为 uint32_t 读取：0xAABBGGRR
- 这是因为 x86/ARM 通常使用小端字节序

示例：红色在内存中
```
偏移 0: 0xFF (R)
偏移 1: 0x00 (G)
偏移 2: 0x00 (B)
偏移 3: 0xFF (A)
作为 uint32_t: 0xFF0000FF
```

### AndroidBitmap API
- `AndroidBitmap_getInfo()`：获取 Bitmap 信息（宽高、stride、格式等）
- `AndroidBitmap_lockPixels()`：锁定像素缓冲区获取指针
- `AndroidBitmap_unlockPixels()`：解锁像素缓冲区
- `stride`：每行的字节数（可能大于 width * 4，因为内存对齐）

## 关键验证点

### 1. 字节序验证
```cpp
uint32_t color = 0xFF000000 | (green << 8);  // Native: ABGR
// 对应 Java: Color.argb(255, 0, green, 0)
```

### 2. Stride 处理
```cpp
uint8_t* line = (uint8_t*)pixels + y * info.stride;
// 不能直接用 y * width * 4，因为 stride 可能更大
```

### 3. 格式转换
```cpp
// Native ABGR -> Java ARGB
uint8_t a = (nativeColor >> 24) & 0xFF;
uint8_t b = (nativeColor >> 16) & 0xFF;
uint8_t g = (nativeColor >> 8) & 0xFF;
uint8_t r = nativeColor & 0xFF;
jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
```

### 4. Buffer 字节序
```kotlin
val buffer = ByteBuffer.allocateDirect(width * height * 4)
buffer.order(ByteOrder.nativeOrder())  // 使用本地字节序
// 填充顺序需要与 Native 格式一致
```

## 实验步骤

1. 运行应用
2. 点击"测试 Java 层操作"
   - 观察彩色条纹图案
   - 查看日志中的像素值

3. 点击"测试 Native 层操作"
   - 观察绿色渐变图案
   - 对比 Java 读取和 Native 读取的结果

4. 点击"测试 copyFromBuffer"
   - 观察棋盘格图案
   - 验证 Buffer 数据传输的正确性

5. 点击"对比测试"
   - 观察三种方式绘制的区别
   - 验证颜色渐变的一致性

6. 点击"保存当前图片"
   - 将测试结果保存到相册
   - 可以进一步分析图片数据

## 预期结果

1. **Java 层**：能正确显示彩色条纹，像素值与设置值一致
2. **Native 层**：能正确显示绿色渐变，证明内存排布理解正确
3. **Buffer 方式**：能正确显示棋盘格，证明字节序处理正确
4. **对比测试**：三个区域应该有清晰的分界，渐变平滑

## 常见问题

### 1. 颜色显示不正确
- 检查字节序设置
- 验证 RGBA vs ARGB vs ABGR 的转换
- 确认 stride 的正确使用

### 2. 图片保存失败
- 检查存储权限
- Android 10+ 需要使用 App 专属目录或 MediaStore

### 3. Native 层崩溃
- 确保 `AndroidBitmap_lockPixels()` 和 `unlockPixels()` 配对
- 检查数组边界，避免越界访问
- 验证 Bitmap 格式是否为 ARGB_8888

## 扩展实验

1. 测试其他 Bitmap 格式（RGB_565, ALPHA_8 等）
2. 性能对比：Java vs Native vs Buffer
3. 测试不同对齐的 stride 值
4. 实现更复杂的图像处理算法
5. 测试 Bitmap.copyPixelsFromBuffer 和 copyPixelsToBuffer 的性能

## 技术要点总结

- **ARGB_8888** 是最常用的格式，每像素 4 字节
- **Java** 使用大端序表示颜色 (0xAARRGGBB)
- **Native** 内存实际排布受 CPU 字节序影响（小端序：RGBA 在内存中）
- **Stride** 必须考虑，不等于 width * bytesPerPixel
- **字节序** 在 Buffer 操作时尤为重要
- **格式转换** 在 Java/Native 交互时需要正确处理

## 参考资料

- [Android Bitmap 官方文档](https://developer.android.com/reference/android/graphics/Bitmap)
- [NDK Bitmap API](https://developer.android.com/ndk/reference/group/bitmap)
- [字节序说明](https://en.wikipedia.org/wiki/Endianness)

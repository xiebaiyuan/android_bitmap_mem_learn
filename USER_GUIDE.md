# Bitmap 内存排布验证实验 - 使用指南

## 快速开始

### 1. 编译运行
```bash
# 在 Android Studio 中打开项目
# 点击 Run 按钮或按 Shift+F10
```

### 2. 主界面功能

#### 基础测试
- **测试 Java 层操作**
  - 创建 100x100 的 ARGB_8888 Bitmap
  - 使用 `setPixel()` 绘制 6 条彩色条纹
  - 验证 `getPixel()` 读取的颜色值
  - 查看日志中的 ARGB 分量

- **测试 Native 层操作**
  - 使用 `AndroidBitmap_lockPixels()` 直接操作内存
  - 绘制绿色渐变（Y 轴方向）
  - 对比 Java 和 Native 读取的结果
  - 验证字节序转换

- **测试 copyFromBuffer**
  - 创建 `ByteBuffer` 并填充黑白棋盘格数据
  - 使用 `copyPixelsFromBuffer()` 导入数据
  - 使用 `copyPixelsToBuffer()` 验证导出
  - 检查字节序设置

- **对比测试**
  - 左侧：Java 红色渐变
  - 中间：Native 绿色渐变
  - 右侧：Buffer 蓝色渐变
  - 验证三种方式的一致性

- **保存当前图片**
  - 将当前显示的 Bitmap 保存为 PNG
  - 保存位置：`Pictures/bitmap_test_YYYYMMDD_HHMMSS.png`

#### 高级分析
点击 **🔬 高级内存分析** 进入高级测试界面

### 3. 高级测试界面

#### 分析 Bitmap 结构
- 显示 Bitmap 的详细信息
  - 尺寸、配置、字节数
  - RowBytes 和内存对齐
  - AllocationByteCount
- 分析特定像素的 ARGB 值
- Hex Dump 查看像素数据

#### 字节序测试
- 设置特定的 ARGB 值
- 查看 Java Int 表示
- 查看 Buffer 字节序
- 查看 Native 内存排布
- 对比三者的差异

**关键点**：
```
Java:   0xAARRGGBB
Buffer: [RR GG BB AA] (取决于字节序设置)
Native: 内存中实际为 [RR GG BB AA] (小端序系统)
```

#### Buffer 往返测试
- 创建彩色块图案
- 导出到 Buffer
- 从 Buffer 导入新 Bitmap
- 比较原始和新 Bitmap 的差异
- 验证数据完整性

#### 创建渐变测试
- 生成 256x256 的彩色渐变
- X 轴：红色渐变
- Y 轴：绿色渐变
- 采样关键点验证

#### 像素字节级分析
- 设置特殊像素值（如 0x11223344）
- 查看 Java 读取结果
- 查看 Buffer 字节排列
- 查看 Native 内存布局
- 详细的字节级对比

## 实验验证要点

### 1. ARGB_8888 格式理解

**Java 层**：
```kotlin
val color = Color.argb(255, 255, 0, 0)  // 红色
// color = 0xFFFF0000
```

**Native 层（小端序）**：
```cpp
uint32_t color = 0xFF0000FF;  // 红色 (ABGR)
// 内存: [FF 00 00 FF]
//        R  G  B  A
```

### 2. 字节序转换

**Java -> Native**：
```cpp
// Java: 0xAARRGGBB
uint8_t a = (javaColor >> 24) & 0xFF;
uint8_t r = (javaColor >> 16) & 0xFF;
uint8_t g = (javaColor >> 8) & 0xFF;
uint8_t b = javaColor & 0xFF;
uint32_t nativeColor = (a << 24) | (b << 16) | (g << 8) | r;
```

**Native -> Java**：
```cpp
// Native: 0xAABBGGRR
uint8_t r = nativeColor & 0xFF;
uint8_t g = (nativeColor >> 8) & 0xFF;
uint8_t b = (nativeColor >> 16) & 0xFF;
uint8_t a = (nativeColor >> 24) & 0xFF;
jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
```

### 3. Stride 处理

**错误做法**：
```cpp
uint32_t* pixel = (uint32_t*)pixels + y * width + x;
```

**正确做法**：
```cpp
uint8_t* line = (uint8_t*)pixels + y * info.stride;
uint32_t* pixel = (uint32_t*)line + x;
```

**原因**：stride 可能大于 `width * 4`，用于内存对齐。

### 4. ByteBuffer 操作

**设置字节序**：
```kotlin
val buffer = ByteBuffer.allocateDirect(size)
buffer.order(ByteOrder.nativeOrder())  // 重要！
```

**填充像素**：
```kotlin
// ARGB_8888 在 Buffer 中的顺序
buffer.put(red.toByte())
buffer.put(green.toByte())
buffer.put(blue.toByte())
buffer.put(alpha.toByte())
```

## 常见问题排查

### 问题 1：颜色显示错误

**症状**：红蓝互换、颜色不对

**原因**：
- 字节序理解错误
- RGBA vs ARGB vs ABGR 混淆
- 未考虑小端序

**解决**：
1. 查看高级测试 > 字节序测试
2. 对比 Java 和 Native 的值
3. 检查 Buffer 的字节序设置

### 问题 2：图像偏移或错位

**症状**：图像斜着显示、花屏

**原因**：
- 未正确使用 stride
- 直接用 width 计算偏移

**解决**：
```cpp
// 使用 stride 而非 width * 4
uint8_t* line = (uint8_t*)pixels + y * info.stride;
```

### 问题 3：Native 层崩溃

**症状**：应用闪退、SIGSEGV

**原因**：
- 未配对 lock/unlock
- 数组越界
- 空指针访问

**解决**：
1. 确保 `lockPixels()` 成功
2. 检查边界条件
3. 始终配对 `unlockPixels()`

### 问题 4：Buffer 数据不匹配

**症状**：导入导出后数据变化

**原因**：
- 字节序不一致
- Buffer 未 rewind
- 大小计算错误

**解决**：
```kotlin
buffer.order(ByteOrder.nativeOrder())
buffer.rewind()  // 重置位置
bitmap.copyPixelsFromBuffer(buffer)
```

## 日志分析技巧

### 1. Logcat 过滤
```
Tag: BitmapNative
```

### 2. 关键日志
- `Bitmap Info`: 查看尺寸和 stride
- `First pixel`: 第一个像素的值
- `Memory Layout Analysis`: 内存排布信息

### 3. Hex 值对比
```
Java:   0xFFFF0000  (红色)
Native: 0xFF0000FF  (同样是红色，但字节序不同)
```

## 扩展实验建议

### 1. 性能测试
```kotlin
val start = System.nanoTime()
// 执行操作
val duration = System.nanoTime() - start
log("耗时: ${duration / 1_000_000}ms")
```

### 2. 不同格式测试
```kotlin
Bitmap.Config.RGB_565    // 2 bytes/pixel
Bitmap.Config.ALPHA_8    // 1 byte/pixel
Bitmap.Config.RGBA_F16   // 8 bytes/pixel (API 26+)
```

### 3. 大图测试
```kotlin
val largeBitmap = Bitmap.createBitmap(4096, 4096, Bitmap.Config.ARGB_8888)
// 测试 stride 对齐
// 测试性能差异
```

### 4. 图像处理算法
- 灰度转换
- 模糊效果
- 色彩调整
- 边缘检测

## 学习路径

1. **基础理解**（30分钟）
   - 运行所有基础测试
   - 观察结果和日志
   - 理解 ARGB_8888 格式

2. **深入分析**（1小时）
   - 运行所有高级测试
   - 分析字节序差异
   - 理解内存排布

3. **实践验证**（2小时）
   - 修改代码尝试不同颜色
   - 尝试不同尺寸的 Bitmap
   - 实现简单图像处理

4. **性能优化**（3小时）
   - 对比三种方式的性能
   - 优化 Native 代码
   - 批量处理测试

## 参考代码示例

### 创建渐变 Bitmap (Java)
```kotlin
fun createGradient(width: Int, height: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    for (y in 0 until height) {
        val value = (y * 255 / height)
        for (x in 0 until width) {
            bitmap.setPixel(x, y, Color.rgb(value, value, value))
        }
    }
    return bitmap
}
```

### 填充 Bitmap (Native)
```cpp
void fillGradient(JNIEnv* env, jobject bitmap) {
    AndroidBitmapInfo info;
    void* pixels;
    
    AndroidBitmap_getInfo(env, bitmap, &info);
    AndroidBitmap_lockPixels(env, bitmap, &pixels);
    
    for (int y = 0; y < info.height; y++) {
        uint8_t* line = (uint8_t*)pixels + y * info.stride;
        uint32_t* pixel = (uint32_t*)line;
        
        uint8_t value = (y * 255 / info.height);
        uint32_t color = 0xFF000000 | (value << 16) | (value << 8) | value;
        
        for (int x = 0; x < info.width; x++) {
            *pixel++ = color;
        }
    }
    
    AndroidBitmap_unlockPixels(env, bitmap);
}
```

### ByteBuffer 操作
```kotlin
fun createBitmapFromBuffer(width: Int, height: Int): Bitmap {
    val buffer = ByteBuffer.allocateDirect(width * height * 4)
    buffer.order(ByteOrder.nativeOrder())
    
    for (y in 0 until height) {
        for (x in 0 until width) {
            val value = ((x + y) * 255 / (width + height)).toByte()
            buffer.put(value)  // R
            buffer.put(value)  // G
            buffer.put(value)  // B
            buffer.put(0xFF.toByte())  // A
        }
    }
    
    buffer.rewind()
    
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.copyPixelsFromBuffer(buffer)
    
    return bitmap
}
```

## 总结

通过本实验，你应该掌握：

1. ✅ ARGB_8888 格式的内存表示
2. ✅ Java 和 Native 层的字节序差异
3. ✅ AndroidBitmap API 的使用
4. ✅ ByteBuffer 的正确使用方法
5. ✅ Stride 和内存对齐的重要性
6. ✅ 格式转换的正确方法

**下一步**：尝试实现自己的图像处理算法！

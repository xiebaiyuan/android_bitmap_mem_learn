# Bitmap 字节序快速参考

## 一图看懂 ARGB_8888

```
┌─────────────────────────────────────────────────────────────┐
│                  Android Bitmap ARGB_8888                    │
│                     字节序对照表                              │
└─────────────────────────────────────────────────────────────┘

【Java 层】
  Color.argb(255, 255, 0, 0)  →  0xFFFF0000
  
  Int 值 (32位):
  ┌───┬───┬───┬───┐
  │ FF│ FF│ 00│ 00│
  └───┴───┴───┴───┘
    ↑   ↑   ↑   ↑
    │   │   │   └─ Blue  (bit 0-7)
    │   │   └───── Green (bit 8-15)
    │   └───────── Red   (bit 16-23)
    └───────────── Alpha (bit 24-31)

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

【内存层】实际字节排列 (地址从左到右增长)

  地址:  0x00  0x01  0x02  0x03
         ┌───┬───┬───┬───┐
  内存:  │ FF│ 00│ 00│ FF│
         └───┴───┴───┴───┘
           ↑   ↑   ↑   ↑
           │   │   │   └─ Alpha = 255
           │   │   └───── Blue  = 0
           │   └───────── Green = 0
           └───────────── Red   = 255
  
  格式: RGBA (R在第一个字节)

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

【Native 层】(C/C++)

  方式 1: 逐字节访问
  ┌──────────────────────────────────────┐
  │ uint8_t* pixel = (uint8_t*)pixels;   │
  │ uint8_t r = pixel[0];  // 0xFF       │
  │ uint8_t g = pixel[1];  // 0x00       │
  │ uint8_t b = pixel[2];  // 0x00       │
  │ uint8_t a = pixel[3];  // 0xFF       │
  └──────────────────────────────────────┘

  方式 2: uint32 访问 (小端序)
  ┌──────────────────────────────────────┐
  │ uint32_t value = *(uint32_t*)pixels; │
  │ // value = 0xFF0000FF                │
  │ //          ││││└└└└─ Red   (低位)  │
  │ //          ││└└───── Green          │
  │ //          └└─────── Blue           │
  │ //          └──────── Alpha (高位)   │
  └──────────────────────────────────────┘

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

【ByteBuffer 层】(Kotlin/Java)

  ┌─────────────────────────────────────────────┐
  │ val buffer = ByteBuffer.allocate(4)         │
  │ buffer.order(ByteOrder.nativeOrder())       │
  │ bitmap.copyPixelsToBuffer(buffer)           │
  │                                             │
  │ buffer.get(0) = 0xFF  // Red                │
  │ buffer.get(1) = 0x00  // Green              │
  │ buffer.get(2) = 0x00  // Blue               │
  │ buffer.get(3) = 0xFF  // Alpha              │
  └─────────────────────────────────────────────┘

━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
```

## 常见颜色的内存排布

| 颜色 | Java 值 | 内存 [0][1][2][3] | 说明 |
|-----|---------|------------------|------|
| 🔴 红色 | 0xFFFF0000 | FF 00 00 FF | R=255, G=0, B=0, A=255 |
| 🟢 绿色 | 0xFF00FF00 | 00 FF 00 FF | R=0, G=255, B=0, A=255 |
| 🔵 蓝色 | 0xFF0000FF | 00 00 FF FF | R=0, G=0, B=255, A=255 |
| 🟡 黄色 | 0xFFFFFF00 | FF FF 00 FF | R=255, G=255, B=0, A=255 |
| 🟣 品红 | 0xFFFF00FF | FF 00 FF FF | R=255, G=0, B=255, A=255 |
| 🔵 青色 | 0xFF00FFFF | 00 FF FF FF | R=0, G=255, B=255, A=255 |
| ⚪ 白色 | 0xFFFFFFFF | FF FF FF FF | R=255, G=255, B=255, A=255 |
| ⚫ 黑色 | 0xFF000000 | 00 00 00 FF | R=0, G=0, B=0, A=255 |
| 🔴 半透明红 | 0x80FF0000 | FF 00 00 80 | R=255, G=0, B=0, A=128 |

## 格式转换速查

### Java → Native (写入)
```kotlin
// Kotlin
val javaColor: Int = 0xAARRGGBB
val a = Color.alpha(javaColor)
val r = Color.red(javaColor)
val g = Color.green(javaColor)
val b = Color.blue(javaColor)
```
```cpp
// C++ (逐字节写入)
uint8_t* pixel = (uint8_t*)pixels;
pixel[0] = r;
pixel[1] = g;
pixel[2] = b;
pixel[3] = a;
```

### Native → Java (读取)
```cpp
// C++
uint8_t* pixel = (uint8_t*)pixels;
uint8_t r = pixel[0];
uint8_t g = pixel[1];
uint8_t b = pixel[2];
uint8_t a = pixel[3];

jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
```

### uint32 转换 (小端序)
```cpp
// Native uint32 → Java int
uint32_t nativeValue = 0xAABBGGRR;  // 内存: [RR GG BB AA]

uint8_t r = (nativeValue >> 0) & 0xFF;
uint8_t g = (nativeValue >> 8) & 0xFF;
uint8_t b = (nativeValue >> 16) & 0xFF;
uint8_t a = (nativeValue >> 24) & 0xFF;

jint javaColor = (a << 24) | (r << 16) | (g << 8) | b;
// Result: 0xAARRGGBB
```

## 常见错误

### ❌ 错误 1: 假设内存是 ARGB
```cpp
// 错误!
uint8_t* pixel = (uint8_t*)pixels;
uint8_t a = pixel[0];  // 实际是 R!
uint8_t r = pixel[1];  // 实际是 G!
uint8_t g = pixel[2];  // 实际是 B!
uint8_t b = pixel[3];  // 实际是 A!
```

### ❌ 错误 2: 忘记 ByteOrder
```kotlin
// 错误!
val buffer = ByteBuffer.allocate(size)
// 默认是 BIG_ENDIAN，可能导致字节序错误

// 正确!
val buffer = ByteBuffer.allocate(size)
buffer.order(ByteOrder.nativeOrder())
```

### ❌ 错误 3: 直接复制 Java int 到内存
```cpp
// 错误!
jint javaColor = 0xFFFF0000;
*((uint32_t*)pixel) = javaColor;  // 字节序不匹配!

// 正确!
uint8_t a = (javaColor >> 24) & 0xFF;
uint8_t r = (javaColor >> 16) & 0xFF;
uint8_t g = (javaColor >> 8) & 0xFF;
uint8_t b = (javaColor >> 0) & 0xFF;
pixel[0] = r;
pixel[1] = g;
pixel[2] = b;
pixel[3] = a;
```

## 调试技巧

### 1. Hex Dump
```kotlin
fun hexDump(bitmap: Bitmap) {
    val buffer = ByteBuffer.allocate(16)  // 4 pixels
    buffer.order(ByteOrder.nativeOrder())
    bitmap.copyPixelsToBuffer(buffer)
    buffer.rewind()
    
    for (i in 0 until 16) {
        print("${String.format("%02X ", buffer.get(i).toInt() and 0xFF)}")
        if ((i + 1) % 4 == 0) println()  // 每 4 字节换行
    }
}
```

### 2. Native Log
```cpp
void logPixel(uint8_t* pixel) {
    LOGD("Pixel: [%02X %02X %02X %02X]", 
         pixel[0], pixel[1], pixel[2], pixel[3]);
    LOGD("  R=%d, G=%d, B=%d, A=%d",
         pixel[0], pixel[1], pixel[2], pixel[3]);
}
```

### 3. 对比验证
```kotlin
// 设置已知颜色
bitmap.setPixel(0, 0, 0xFFFF0000)  // 红色

// 读取验证
val color = bitmap.getPixel(0, 0)
assert(Color.red(color) == 255)
assert(Color.green(color) == 0)
assert(Color.blue(color) == 0)
assert(Color.alpha(color) == 255)
```

## 记忆口诀

```
Android Bitmap 记心间，
ARGB 只是名称叫，
内存排布是 RGBA，
Red 在前 Alpha 后。

逐字节访问最安全，
pixel[0] 就是 Red，
uint32 要看字节序，
小端系统 AABBGGRR。

Java 表示 AARRGGBB，
转换时要做位移，
ByteBuffer 要设序，
nativeOrder 不会错。
```

## 快速测试代码

```kotlin
// 一键测试
fun quickTest() {
    val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    bitmap.setPixel(0, 0, 0xFFFF0000)  // 红色
    
    val buffer = ByteBuffer.allocate(4)
    buffer.order(ByteOrder.nativeOrder())
    bitmap.copyPixelsToBuffer(buffer)
    buffer.rewind()
    
    println("内存: [${String.format("%02X %02X %02X %02X",
        buffer.get(0), buffer.get(1), buffer.get(2), buffer.get(3))}]")
    
    // 期望输出: 内存: [FF 00 00 FF]
    //          即: [R  G  B  A]
}
```

---

**记住**: Android ARGB_8888 = 内存中的 RGBA 排列！

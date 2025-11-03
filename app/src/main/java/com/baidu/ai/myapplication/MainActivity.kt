package com.baidu.ai.myapplication

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.text.method.ScrollingMovementMethod
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.baidu.ai.myapplication.databinding.ActivityMainBinding
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentBitmap: Bitmap? = null
    private val REQUEST_PERMISSION = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // TextView 不需要独立滚动，使用外层 ScrollView 即可
        
        setupListeners()
        requestPermissions()
        
        log("应用启动成功，准备进行 Bitmap 内存排布验证实验")
    }

    private fun setupListeners() {
        binding.btnTestJava.setOnClickListener {
            testJavaLayer()
        }
        
        binding.btnTestNative.setOnClickListener {
            testNativeLayer()
        }
        
        binding.btnTestCopyBuffer.setOnClickListener {
            testCopyFromBuffer()
        }
        
        binding.btnTestComparison.setOnClickListener {
            testComparison()
        }
        
        binding.btnSaveBitmap.setOnClickListener {
            saveBitmap()
        }
        
        binding.btnViewSavedImages.setOnClickListener {
            viewSavedImages()
        }
        
        binding.btnTestByteOrder.setOnClickListener {
            testByteOrderExplained()
        }
        
        binding.btnAdvancedTest.setOnClickListener {
            startActivity(Intent(this, AdvancedTestActivity::class.java))
        }
    }

    private fun requestPermissions() {
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    REQUEST_PERMISSION
                )
            }
        }
    }

    /**
     * 测试 Java 层 Bitmap 操作
     */
    private fun testJavaLayer() {
        log("\n========== 测试 Java 层操作 ==========")
        
        // 创建一个 100x100 的 ARGB_8888 格式 Bitmap
        val width = 100
        val height = 100
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        log("创建 Bitmap: ${width}x${height}, Config: ${bitmap.config}")
        log("ByteCount: ${bitmap.byteCount}, RowBytes: ${bitmap.rowBytes}")
        log("AllocationByteCount: ${bitmap.allocationByteCount}")
        
        // 绘制彩色条纹模式
        val colors = intArrayOf(
            Color.RED,      // 红色
            Color.GREEN,    // 绿色  
            Color.BLUE,     // 蓝色
            Color.YELLOW,   // 黄色
            Color.CYAN,     // 青色
            Color.MAGENTA   // 品红
        )
        
        val stripeHeight = height / colors.size
        for (i in colors.indices) {
            val startY = i * stripeHeight
            val endY = if (i == colors.size - 1) height else (i + 1) * stripeHeight
            
            for (y in startY until endY) {
                for (x in 0 until width) {
                    bitmap.setPixel(x, y, colors[i])
                }
            }
        }
        
        log("绘制完成 ${colors.size} 条彩色条纹")
        
        // 验证像素读取
        log("\n验证像素值 (Java):")
        for (i in colors.indices) {
            val y = i * stripeHeight + stripeHeight / 2
            val pixel = bitmap.getPixel(0, y)
            log("条纹 $i at (0,$y): ARGB(${Color.alpha(pixel)}, ${Color.red(pixel)}, ${Color.green(pixel)}, ${Color.blue(pixel)})")
        }
        
        currentBitmap = bitmap
        binding.imageView.setImageBitmap(bitmap)
    }

    /**
     * 测试 Native 层 Bitmap 操作
     */
    private fun testNativeLayer() {
        log("\n========== 测试 Native 层操作 ==========")
        
        val width = 100
        val height = 100
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        log("创建 Bitmap: ${width}x${height}, Config: ${bitmap.config}")
        
        // 调用 Native 方法绘制渐变图案
        nativeFillBitmap(bitmap, width, height)
        
        log("Native 层绘制完成")
        
        // 验证 Native 绘制结果
        log("\n验证 Native 绘制结果 (Java 读取):")
        for (y in 0 until height step 20) {
            val pixel = bitmap.getPixel(0, y)
            log("at (0,$y): ARGB(${Color.alpha(pixel)}, ${Color.red(pixel)}, ${Color.green(pixel)}, ${Color.blue(pixel)})")
        }
        
        // 调用 Native 方法读取像素
        val nativePixels = nativeReadPixels(bitmap, width, height)
        log("\nNative 层读取前 5 个像素值:")
        for (i in 0 until minOf(5, nativePixels.size)) {
            val pixel = nativePixels[i]
            log("Pixel $i: ARGB(${Color.alpha(pixel)}, ${Color.red(pixel)}, ${Color.green(pixel)}, ${Color.blue(pixel)})")
        }
        
        currentBitmap = bitmap
        binding.imageView.setImageBitmap(bitmap)
    }

    /**
     * 测试 copyFromBuffer API
     */
    private fun testCopyFromBuffer() {
        log("\n========== 测试 copyFromBuffer ==========")
        
        val width = 100
        val height = 100
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        // 创建 ByteBuffer 并填充数据
        val buffer = ByteBuffer.allocateDirect(width * height * 4)
        buffer.order(ByteOrder.nativeOrder())
        
        log("创建 ByteBuffer, capacity: ${buffer.capacity()}, order: ${buffer.order()}")
        
        // 填充棋盘格图案
        for (y in 0 until height) {
            for (x in 0 until width) {
                val isBlack = (x / 10 + y / 10) % 2 == 0
                val color = if (isBlack) {
                    Color.BLACK
                } else {
                    Color.WHITE
                }
                
                // ARGB_8888 格式：每个像素 4 字节
                // 注意字节序！Android 通常是 RGBA 或 ABGR
                buffer.put(Color.red(color).toByte())
                buffer.put(Color.green(color).toByte())
                buffer.put(Color.blue(color).toByte())
                buffer.put(Color.alpha(color).toByte())
            }
        }
        
        buffer.rewind()
        
        // 使用 copyPixelsFromBuffer
        bitmap.copyPixelsFromBuffer(buffer)
        log("copyPixelsFromBuffer 完成")
        
        // 验证结果
        buffer.rewind()
        val verifyBuffer = ByteBuffer.allocate(width * height * 4)
        bitmap.copyPixelsToBuffer(verifyBuffer)
        verifyBuffer.rewind()
        
        log("\n验证前 10 个字节:")
        for (i in 0 until 10) {
            log("Byte $i: buffer=${buffer.get(i).toInt() and 0xFF}, bitmap=${verifyBuffer.get(i).toInt() and 0xFF}")
        }
        
        // 验证特定像素
        log("\n验证棋盘格像素:")
        val testPoints = arrayOf(
            Pair(5, 5),   // 黑色区域
            Pair(15, 5),  // 白色区域
            Pair(5, 15),  // 白色区域
            Pair(15, 15)  // 黑色区域
        )
        for ((x, y) in testPoints) {
            val pixel = bitmap.getPixel(x, y)
            log("at ($x,$y): ARGB(${Color.alpha(pixel)}, ${Color.red(pixel)}, ${Color.green(pixel)}, ${Color.blue(pixel)})")
        }
        
        currentBitmap = bitmap
        binding.imageView.setImageBitmap(bitmap)
    }

    /**
     * 对比测试：Java vs Native vs Buffer
     */
    private fun testComparison() {
        log("\n========== 对比测试 ==========")
        
        val width = 200
        val height = 100
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        // 左侧 1/3：Java 绘制
        log("绘制左侧区域 (Java)...")
        for (y in 0 until height) {
            val color = Color.rgb((y * 255 / height), 0, 0) // 红色渐变
            for (x in 0 until width / 3) {
                bitmap.setPixel(x, y, color)
            }
        }
        
        // 中间 1/3：Native 绘制
        log("绘制中间区域 (Native)...")
        nativeFillRegion(bitmap, width / 3, 0, width / 3, height)
        
        // 右侧 1/3：Buffer 绘制  
        log("绘制右侧区域 (Buffer)...")
        val buffer = ByteBuffer.allocateDirect(width / 3 * height * 4)
        buffer.order(ByteOrder.nativeOrder())
        
        for (y in 0 until height) {
            val blue = (y * 255 / height).toByte()
            for (x in 0 until width / 3) {
                buffer.put(0.toByte())      // R
                buffer.put(0.toByte())      // G
                buffer.put(blue)            // B
                buffer.put(0xFF.toByte())   // A
            }
        }
        
        buffer.rewind()
        
        // 创建临时 bitmap 用于接收 buffer 数据
        val tempBitmap = Bitmap.createBitmap(width / 3, height, Bitmap.Config.ARGB_8888)
        tempBitmap.copyPixelsFromBuffer(buffer)
        
        // 复制到主 bitmap
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawBitmap(tempBitmap, (width * 2 / 3).toFloat(), 0f, null)
        
        log("对比测试完成!")
        log("左侧: Java 红色渐变")
        log("中间: Native 绿色渐变")
        log("右侧: Buffer 蓝色渐变")
        
        currentBitmap = bitmap
        binding.imageView.setImageBitmap(bitmap)
    }

    /**
     * 详细验证内存字节序
     * 
     * 核心原理：
     * 1. 设置一个已知的特殊颜色值
     * 2. 从多个层面读取这个像素
     * 3. 对比分析确定真实的内存排布
     */
    private fun testByteOrderExplained() {
        log("\n========================================")
        log("====== 内存字节序验证实验 ======")
        log("========================================\n")

        // 创建一个 4x1 的 Bitmap
        val bitmap = Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888)

        log("步骤 1: 设置特殊的测试颜色")
        log("----------------------------------------")

        // 测试颜色（保持原样）
        val testColors = arrayOf(
            Pair(0xFFFF0000.toInt(), "纯红色"),
            Pair(0xFF00FF00.toInt(), "纯绿色"),
            Pair(0xFF0000FF.toInt(), "纯蓝色"),
            Pair(0x80102030.toInt(), "特殊值 (A=80, R=10, G=20, B=30)")
        )
        
        for (i in testColors.indices) {
            val (color, desc) = testColors[i]
            bitmap.setPixel(i, 0, color)
            
            log("像素 $i: $desc")
            log("  Java 值: 0x${Integer.toHexString(color).uppercase()}")
            log("  解析: A=${Color.alpha(color)}, R=${Color.red(color)}, G=${Color.green(color)}, B=${Color.blue(color)}")
        }
        
        log("\n步骤 2: 通过 ByteBuffer 读取内存")
        log("----------------------------------------")

        val buffer = ByteBuffer.allocate(bitmap.byteCount)
        buffer.order(ByteOrder.nativeOrder())
        bitmap.copyPixelsToBuffer(buffer)
        buffer.rewind()

        log("ByteBuffer 字节序: ${buffer.order()}")
        log("")

        // 关键修改：不预设结论，让数据说话
        var detectedFormat = ""

        for (i in 0 until 4) {
            val offset = i * 4
            val b0 = buffer.get(offset).toInt() and 0xFF
            val b1 = buffer.get(offset + 1).toInt() and 0xFF
            val b2 = buffer.get(offset + 2).toInt() and 0xFF
            val b3 = buffer.get(offset + 3).toInt() and 0xFF

            val (color, desc) = testColors[i]

            log("像素 $i ($desc):")
            log("  内存字节: [${String.format("%02X %02X %02X %02X", b0, b1, b2, b3)}]")

            val expectedA = Color.alpha(color)
            val expectedR = Color.red(color)
            val expectedG = Color.green(color)
            val expectedB = Color.blue(color)

            log("  期望值: A=${String.format("%02X", expectedA)}, " +
                    "R=${String.format("%02X", expectedR)}, " +
                    "G=${String.format("%02X", expectedG)}, " +
                    "B=${String.format("%02X", expectedB)})")

            // 格式检测逻辑（保持原样）
            when {
                b0 == expectedR && b1 == expectedG && b2 == expectedB && b3 == expectedA -> {
                    log("  ✓ 格式判定: RGBA")
                    if (detectedFormat.isEmpty()) detectedFormat = "RGBA"
                }
                b0 == expectedA && b1 == expectedR && b2 == expectedG && b3 == expectedB -> {
                    log("  ✓ 格式判定: ARGB")
                    if (detectedFormat.isEmpty()) detectedFormat = "ARGB"
                }
                b0 == expectedA && b1 == expectedB && b2 == expectedG && b3 == expectedR -> {
                    log("  ✓ 格式判定: ABGR")
                    if (detectedFormat.isEmpty()) detectedFormat = "ABGR"
                }
                b0 == expectedB && b1 == expectedG && b2 == expectedR && b3 == expectedA -> {
                    log("  ✓ 格式判定: BGRA")
                    if (detectedFormat.isEmpty()) detectedFormat = "BGRA"
                }
                else -> log("  ? 未知格式")
            }
            log("")
        }


        log("\n步骤 3: Native 层验证")
        val nativeInfo = nativeAnalyzeByteOrder(bitmap)
        log(nativeInfo)


        log("\n步骤 4: 数据驱动结论")
        log("----------------------------------------")

        // 关键修改：根据实际检测结果输出结论
        log("基于实际内存分析，检测到的格式: $detectedFormat")

        when (detectedFormat) {
            "RGBA" -> {
                log("内存实际布局: [R G B A]")
                log("即: byte[0]=R, byte[1]=G, byte[2]=B, byte[3]=A")
                log("copyPixelsFromBuffer 应按此顺序解析")
            }
            "ARGB" -> {
                log("内存实际布局: [A R G B]")
                log("即: byte[0]=A, byte[1]=R, byte[2]=G, byte[3]=B")
                log("copyPixelsFromBuffer 应按此顺序解析")
            }
            "ABGR" -> {
                log("内存实际布局: [A B G R]")
                log("即: byte[0]=A, byte[1]=B, byte[2]=G, byte[3]=R")
                log("这是小端系统下 0xAARRGGBB 的存储方式")
            }
            "BGRA" -> {
                log("内存实际布局: [B G R A]")
                log("即: byte[0]=B, byte[1]=G, byte[2]=R, byte[3]=A")
                log("copyPixelsFromBuffer 应按此顺序解析")
            }
            else -> log("⚠️ 未能检测到明确格式，请检查测试逻辑")
        }

        log("\n步骤 5: 验证结论一致性")
        log("========================================")
        log("最终确认: Android Bitmap.Config.ARGB_8888 在内存中:")
        log("- Java API视角: ARGB (0xAARRGGBB)")
        log("- Native内存视角: $detectedFormat")
        log("")
        log("实践建议:")
        log("- 使用 getPixel()/setPixel(): 按 0xAARRGGBB 处理")
        log("- 使用 copyPixelsToBuffer(): 按 $detectedFormat 字节顺序解析")
        log("- 注意: 虽然叫 ARGB_8888，实际内存通常是 $detectedFormat")
        log("========================================")

        currentBitmap = bitmap
        binding.imageView.setImageBitmap(bitmap)
    }

    /**
     * 保存 Bitmap 到文件
     */
    private fun saveBitmap() {
        val bitmap = currentBitmap
        if (bitmap == null) {
            Toast.makeText(this, "没有可保存的图片", Toast.LENGTH_SHORT).show()
            return
        }
        
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "bitmap_test_$timestamp.png"
            
            val file = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                // Android 10+ 使用 MediaStore
                File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), fileName)
            } else {
                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), fileName)
            }
            
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            
            log("\n图片已保存: ${file.absolutePath}")
            log("尺寸: ${bitmap.width}x${bitmap.height}")
            log("文件大小: ${file.length() / 1024}KB")
            
            // 显示保存的图片缩略图
            showSavedImagePreview(file)
            
            Toast.makeText(this, "图片已保存并显示", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            log("保存图片失败: ${e.message}")
            Toast.makeText(this, "保存失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 显示保存的图片预览
     */
    private fun showSavedImagePreview(file: File) {
        try {
            // 读取保存的图片
            val savedBitmap = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            
            if (savedBitmap != null) {
                // 在 ImageView 中显示
                binding.imageView.setImageBitmap(savedBitmap)
                
                // 添加边框效果表示这是已保存的图片
                binding.imageView.setPadding(8, 8, 8, 8)
                binding.imageView.setBackgroundColor(android.graphics.Color.parseColor("#4CAF50"))
                
                log("✓ 已加载保存的图片进行预览")
                
                // 3秒后恢复原始样式
                binding.imageView.postDelayed({
                    binding.imageView.setPadding(0, 0, 0, 0)
                    binding.imageView.setBackgroundColor(android.graphics.Color.parseColor("#E0E0E0"))
                }, 3000)
            }
        } catch (e: Exception) {
            log("加载保存图片失败: ${e.message}")
        }
    }
    
    /**
     * 查看已保存的图片
     */
    private fun viewSavedImages() {
        log("\n========== 已保存的图片 ==========")
        
        val picturesDir = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        }
        
        if (picturesDir == null || !picturesDir.exists()) {
            log("图片目录不存在")
            Toast.makeText(this, "没有找到图片目录", Toast.LENGTH_SHORT).show()
            return
        }
        
        // 查找所有 bitmap_test 开头的 PNG 文件
        val savedImages = picturesDir.listFiles { file ->
            file.isFile && file.name.startsWith("bitmap_test_") && file.name.endsWith(".png")
        }?.sortedByDescending { it.lastModified() }  // 按时间倒序
        
        if (savedImages.isNullOrEmpty()) {
            log("没有找到已保存的图片")
            log("提示: 先测试并保存一些图片")
            Toast.makeText(this, "还没有保存过图片", Toast.LENGTH_SHORT).show()
            return
        }
        
        log("找到 ${savedImages.size} 张图片:")
        log("")
        
        savedImages.forEachIndexed { index, file ->
            val bitmap = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(Date(file.lastModified()))
            
            log("${index + 1}. ${file.name}")
            log("   时间: $date")
            if (bitmap != null) {
                log("   尺寸: ${bitmap.width}x${bitmap.height}")
                bitmap.recycle()
            }
            log("   大小: ${file.length() / 1024}KB")
            log("")
        }
        
        // 显示最新的一张图片
        if (savedImages.isNotEmpty()) {
            val latestImage = savedImages[0]
            log("正在显示最新的图片: ${latestImage.name}")
            showSavedImagePreview(latestImage)
            
            // 如果有多张图片，提示可以循环查看
            if (savedImages.size > 1) {
                log("\n提示: 点击 ImageView 可以切换到下一张")
                setupImageCycling(savedImages)
            }
        }
    }
    
    private var currentImageIndex = 0
    private var savedImagesList: List<File>? = null
    
    /**
     * 设置图片循环查看
     */
    private fun setupImageCycling(images: List<File>) {
        savedImagesList = images
        currentImageIndex = 0
        
        binding.imageView.setOnClickListener {
            val images = savedImagesList
            if (images != null && images.isNotEmpty()) {
                currentImageIndex = (currentImageIndex + 1) % images.size
                val file = images[currentImageIndex]
                
                log("\n切换到图片 ${currentImageIndex + 1}/${images.size}: ${file.name}")
                showSavedImagePreview(file)
            }
        }
    }

    private fun log(message: String) {
        val currentText = binding.logText.text.toString()
        val newText = if (currentText.startsWith("日志输出区域")) {
            // 如果是初始文本，替换掉
            message
        } else {
            "$currentText\n$message"
        }
        binding.logText.text = newText
        
        // 自动滚动外层 ScrollView 到 TextView 的位置
        binding.logText.post {
            binding.scrollView.post {
                // 滚动到 logText 的底部
                val location = IntArray(2)
                binding.logText.getLocationInWindow(location)
                binding.scrollView.smoothScrollTo(0, binding.logText.bottom)
            }
        }
    }

    // ============ Native 方法声明 ============
    
    /**
     * Native 方法：填充 Bitmap (绿色渐变)
     */
    external fun nativeFillBitmap(bitmap: Bitmap, width: Int, height: Int)
    
    /**
     * Native 方法：读取 Bitmap 像素
     */
    external fun nativeReadPixels(bitmap: Bitmap, width: Int, height: Int): IntArray
    
    /**
     * Native 方法：填充指定区域 (绿色渐变)
     */
    external fun nativeFillRegion(bitmap: Bitmap, startX: Int, startY: Int, width: Int, height: Int)
    
    /**
     * Native 方法：分析字节序
     */
    external fun nativeAnalyzeByteOrder(bitmap: Bitmap): String

    companion object {
        init {
            System.loadLibrary("myapplication")
        }
    }
}
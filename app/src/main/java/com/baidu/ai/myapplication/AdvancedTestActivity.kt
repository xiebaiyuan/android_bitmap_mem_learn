package com.baidu.ai.myapplication

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import androidx.appcompat.app.AppCompatActivity
import com.baidu.ai.myapplication.databinding.ActivityAdvancedTestBinding
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 高级测试界面
 * 提供更详细的内存排布分析和验证
 */
class AdvancedTestActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityAdvancedTestBinding
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityAdvancedTestBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        binding.logText.movementMethod = ScrollingMovementMethod()
        
        setupListeners()
    }
    
    private fun setupListeners() {
        binding.btnAnalyzeBitmap.setOnClickListener {
            analyzeBitmapStructure()
        }
        
        binding.btnTestEndianness.setOnClickListener {
            testEndianness()
        }
        
        binding.btnTestBufferRoundtrip.setOnClickListener {
            testBufferRoundtrip()
        }
        
        binding.btnCreateGradient.setOnClickListener {
            createGradientTest()
        }
        
        binding.btnPixelByteAnalysis.setOnClickListener {
            pixelByteAnalysis()
        }
    }
    
    /**
     * 分析 Bitmap 结构
     */
    private fun analyzeBitmapStructure() {
        log("========== Bitmap 结构分析 ==========\n")
        
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        
        // 填充一些测试数据
        bitmap.setPixel(0, 0, Color.RED)
        bitmap.setPixel(1, 0, Color.GREEN)
        bitmap.setPixel(2, 0, Color.BLUE)
        bitmap.setPixel(3, 0, Color.WHITE)
        
        val info = BitmapMemoryAnalyzer.analyzeBitmapInfo(bitmap)
        log(info)
        
        // 分析特定像素
        log("\n${BitmapMemoryAnalyzer.analyzePixel(bitmap, 0, 0)}")
        log("\n${BitmapMemoryAnalyzer.analyzePixel(bitmap, 1, 0)}")
        log("\n${BitmapMemoryAnalyzer.analyzePixel(bitmap, 2, 0)}")
        
        // Hex Dump
        log("\n${BitmapMemoryAnalyzer.hexDumpPixels(bitmap, 0, 0, 3, 4)}")
        
        binding.imageView.setImageBitmap(bitmap)
    }
    
    /**
     * 测试字节序
     */
    private fun testEndianness() {
        log("========== 字节序测试 ==========\n")
        
        val bitmap = Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888)
        
        // 设置特定颜色
        bitmap.setPixel(0, 0, 0xFFFF0000.toInt())  // 红色
        bitmap.setPixel(1, 0, 0xFF00FF00.toInt())  // 绿色
        bitmap.setPixel(2, 0, 0xFF0000FF.toInt())  // 蓝色
        bitmap.setPixel(3, 0, 0xFFFFFF00.toInt())  // 黄色
        
        log("Java 层设置的颜色:")
        for (i in 0 until 4) {
            val pixel = bitmap.getPixel(i, 0)
            log("Pixel $i: 0x${Integer.toHexString(pixel).uppercase()}")
        }
        
        // 导出到 Buffer 查看字节序
        val buffer = ByteBuffer.allocate(bitmap.byteCount)
        buffer.order(ByteOrder.nativeOrder())
        bitmap.copyPixelsToBuffer(buffer)
        buffer.rewind()
        
        log("\nBuffer 字节序: ${buffer.order()}")
        log("Buffer 内容 (前 16 字节):")
        
        val sb = StringBuilder()
        for (i in 0 until 16) {
            if (i % 4 == 0) sb.append("\nPixel ${i/4}: ")
            sb.append(String.format("%02X ", buffer.get(i).toInt() and 0xFF))
        }
        log(sb.toString())
        
        log("\n字节解析 (假设 RGBA 顺序):")
        buffer.rewind()
        for (i in 0 until 4) {
            val r = buffer.get().toInt() and 0xFF
            val g = buffer.get().toInt() and 0xFF
            val b = buffer.get().toInt() and 0xFF
            val a = buffer.get().toInt() and 0xFF
            log("Pixel $i: R=$r G=$g B=$b A=$a")
        }
        
        // Native 层验证
        log("\nNative 层读取:")
        val nativePixels = nativeReadPixels(bitmap, 4, 1)
        for (i in nativePixels.indices) {
            val pixel = nativePixels[i]
            log("Pixel $i: 0x${Integer.toHexString(pixel).uppercase()}")
        }
        
        binding.imageView.setImageBitmap(bitmap)
    }
    
    /**
     * 测试 Buffer 往返
     */
    private fun testBufferRoundtrip() {
        log("========== Buffer 往返测试 ==========\n")
        
        val originalBitmap = BitmapMemoryAnalyzer.createColorBlocksBitmap(200, 100)
        
        log("原始 Bitmap:")
        log(BitmapMemoryAnalyzer.analyzeBitmapInfo(originalBitmap))
        
        val result = BitmapMemoryAnalyzer.verifyBufferRoundtrip(originalBitmap)
        log("\n$result")
        
        binding.imageView.setImageBitmap(originalBitmap)
    }
    
    /**
     * 创建渐变测试
     */
    private fun createGradientTest() {
        log("========== 渐变测试 ==========\n")
        
        val bitmap = BitmapMemoryAnalyzer.createColorGradientBitmap(256, 256)
        
        log("创建了 256x256 的彩色渐变图")
        log("X 轴: 红色渐变 (0-255)")
        log("Y 轴: 绿色渐变 (0-255)")
        log("对角: 蓝色渐变")
        
        // 采样几个点验证
        log("\n采样点验证:")
        val samples = listOf(
            Triple(0, 0, "左上角"),
            Triple(255, 0, "右上角"),
            Triple(0, 255, "左下角"),
            Triple(255, 255, "右下角"),
            Triple(128, 128, "中心点")
        )
        
        for ((x, y, desc) in samples) {
            val pixel = bitmap.getPixel(x, y)
            log("$desc ($x,$y): R=${Color.red(pixel)} G=${Color.green(pixel)} B=${Color.blue(pixel)}")
        }
        
        binding.imageView.setImageBitmap(bitmap)
    }
    
    /**
     * 像素字节级分析
     */
    private fun pixelByteAnalysis() {
        log("========== 像素字节级分析 ==========\n")
        
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        
        // 设置特殊值便于观察
        bitmap.setPixel(0, 0, 0x11223344)
        bitmap.setPixel(1, 0, 0x55667788.toInt())
        bitmap.setPixel(0, 1, 0x99AABBCC.toInt())
        bitmap.setPixel(1, 1, 0xDDEEFF00.toInt())
        
        log("设置的像素值 (ARGB):")
        log("(0,0): 0x11223344")
        log("(1,0): 0x55667788")
        log("(0,1): 0x99AABBCC")
        log("(1,1): 0xDDEEFF00")
        
        // Java 读取验证
        log("\nJava 读取:")
        for (y in 0 until 2) {
            for (x in 0 until 2) {
                val pixel = bitmap.getPixel(x, y)
                log("($x,$y): 0x${Integer.toHexString(pixel).uppercase()}")
            }
        }
        
        // Buffer 字节分析
        log("\nBuffer 字节分析:")
        val buffer = ByteBuffer.allocate(bitmap.byteCount)
        buffer.order(ByteOrder.nativeOrder())
        bitmap.copyPixelsToBuffer(buffer)
        buffer.rewind()
        
        var index = 0
        for (y in 0 until 2) {
            for (x in 0 until 2) {
                val b0 = buffer.get(index++).toInt() and 0xFF
                val b1 = buffer.get(index++).toInt() and 0xFF
                val b2 = buffer.get(index++).toInt() and 0xFF
                val b3 = buffer.get(index++).toInt() and 0xFF
                
                log("($x,$y): [${String.format("%02X %02X %02X %02X", b0, b1, b2, b3)}]")
            }
        }
        
        // Native 分析
        log("\nNative 内存排布分析:")
        val memoryInfo = getMemoryLayoutInfo(bitmap)
        log(memoryInfo)
        
        binding.imageView.setImageBitmap(bitmap)
    }
    
    private fun log(message: String) {
        val currentText = binding.logText.text.toString()
        val newText = if (currentText.isEmpty()) {
            message
        } else {
            "$currentText\n$message"
        }
        binding.logText.text = newText
        
        binding.logText.post {
            val scrollAmount = binding.logText.layout?.getLineTop(binding.logText.lineCount) ?: 0
            binding.logText.scrollTo(0, scrollAmount)
        }
    }
    
    external fun nativeReadPixels(bitmap: Bitmap, width: Int, height: Int): IntArray
    external fun getMemoryLayoutInfo(bitmap: Bitmap): String
    
    companion object {
        init {
            System.loadLibrary("myapplication")
        }
    }
}

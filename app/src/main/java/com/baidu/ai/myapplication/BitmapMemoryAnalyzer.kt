package com.baidu.ai.myapplication

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Bitmap 内存排布分析工具
 * 
 * 提供详细的内存分析和验证功能
 */
object BitmapMemoryAnalyzer {
    
    private const val TAG = "BitmapMemoryAnalyzer"
    
    /**
     * 分析 Bitmap 的基本信息
     */
    fun analyzeBitmapInfo(bitmap: Bitmap): String {
        val sb = StringBuilder()
        sb.append("=== Bitmap 基本信息 ===\n")
        sb.append("Width: ${bitmap.width}\n")
        sb.append("Height: ${bitmap.height}\n")
        sb.append("Config: ${bitmap.config}\n")
        sb.append("ByteCount: ${bitmap.byteCount}\n")
        sb.append("RowBytes: ${bitmap.rowBytes}\n")
        sb.append("AllocationByteCount: ${bitmap.allocationByteCount}\n")
        sb.append("Density: ${bitmap.density}\n")
        sb.append("HasAlpha: ${bitmap.hasAlpha()}\n")
        sb.append("IsMutable: ${bitmap.isMutable}\n")
        
        // 计算理论值
        val bytesPerPixel = when (bitmap.config) {
            Bitmap.Config.ARGB_8888 -> 4
            Bitmap.Config.RGB_565 -> 2
            Bitmap.Config.ALPHA_8 -> 1
            else -> 0
        }
        val theoreticalRowBytes = bitmap.width * bytesPerPixel
        val theoreticalByteCount = theoreticalRowBytes * bitmap.height
        
        sb.append("\n=== 理论计算值 ===\n")
        sb.append("BytesPerPixel: $bytesPerPixel\n")
        sb.append("理论 RowBytes: $theoreticalRowBytes\n")
        sb.append("理论 ByteCount: $theoreticalByteCount\n")
        sb.append("Padding: ${bitmap.rowBytes - theoreticalRowBytes} bytes/row\n")
        
        return sb.toString()
    }
    
    /**
     * 分析特定像素的详细信息
     */
    fun analyzePixel(bitmap: Bitmap, x: Int, y: Int): String {
        if (x < 0 || x >= bitmap.width || y < 0 || y >= bitmap.height) {
            return "坐标超出范围"
        }
        
        val pixel = bitmap.getPixel(x, y)
        
        val sb = StringBuilder()
        sb.append("=== 像素 ($x, $y) 分析 ===\n")
        sb.append("Java Int 值: 0x${Integer.toHexString(pixel).uppercase()}\n")
        sb.append("Alpha: ${Color.alpha(pixel)} (0x${Integer.toHexString(Color.alpha(pixel)).uppercase()})\n")
        sb.append("Red:   ${Color.red(pixel)} (0x${Integer.toHexString(Color.red(pixel)).uppercase()})\n")
        sb.append("Green: ${Color.green(pixel)} (0x${Integer.toHexString(Color.green(pixel)).uppercase()})\n")
        sb.append("Blue:  ${Color.blue(pixel)} (0x${Integer.toHexString(Color.blue(pixel)).uppercase()})\n")
        
        // 字节分解
        sb.append("\n字节排布 (大端序):\n")
        sb.append("Byte 0 (A): 0x${Integer.toHexString((pixel shr 24) and 0xFF).uppercase()}\n")
        sb.append("Byte 1 (R): 0x${Integer.toHexString((pixel shr 16) and 0xFF).uppercase()}\n")
        sb.append("Byte 2 (G): 0x${Integer.toHexString((pixel shr 8) and 0xFF).uppercase()}\n")
        sb.append("Byte 3 (B): 0x${Integer.toHexString(pixel and 0xFF).uppercase()}\n")
        
        return sb.toString()
    }
    
    /**
     * 比较两个 Bitmap 的差异
     */
    fun compareBitmaps(bitmap1: Bitmap, bitmap2: Bitmap): String {
        val sb = StringBuilder()
        sb.append("=== Bitmap 对比 ===\n")
        
        if (bitmap1.width != bitmap2.width || bitmap1.height != bitmap2.height) {
            sb.append("尺寸不同: ${bitmap1.width}x${bitmap1.height} vs ${bitmap2.width}x${bitmap2.height}\n")
            return sb.toString()
        }
        
        if (bitmap1.config != bitmap2.config) {
            sb.append("格式不同: ${bitmap1.config} vs ${bitmap2.config}\n")
        }
        
        var differentPixels = 0
        var maxDiff = 0
        val width = bitmap1.width
        val height = bitmap1.height
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel1 = bitmap1.getPixel(x, y)
                val pixel2 = bitmap2.getPixel(x, y)
                
                if (pixel1 != pixel2) {
                    differentPixels++
                    
                    val diffA = Math.abs(Color.alpha(pixel1) - Color.alpha(pixel2))
                    val diffR = Math.abs(Color.red(pixel1) - Color.red(pixel2))
                    val diffG = Math.abs(Color.green(pixel1) - Color.green(pixel2))
                    val diffB = Math.abs(Color.blue(pixel1) - Color.blue(pixel2))
                    
                    val totalDiff = diffA + diffR + diffG + diffB
                    if (totalDiff > maxDiff) {
                        maxDiff = totalDiff
                    }
                }
            }
        }
        
        val totalPixels = width * height
        val similarity = (totalPixels - differentPixels) * 100.0 / totalPixels
        
        sb.append("总像素数: $totalPixels\n")
        sb.append("不同像素: $differentPixels\n")
        sb.append("相似度: ${String.format("%.2f", similarity)}%\n")
        sb.append("最大差异: $maxDiff (ARGB 总和)\n")
        
        return sb.toString()
    }
    
    /**
     * 导出 Bitmap 为 ByteBuffer 并分析
     */
    fun exportToBuffer(bitmap: Bitmap): ByteBuffer {
        val buffer = ByteBuffer.allocate(bitmap.byteCount)
        buffer.order(ByteOrder.nativeOrder())
        
        bitmap.copyPixelsToBuffer(buffer)
        buffer.rewind()
        
        Log.d(TAG, "导出到 Buffer: ${buffer.capacity()} bytes")
        Log.d(TAG, "字节序: ${buffer.order()}")
        
        // 打印前 16 字节
        val sb = StringBuilder("前 16 字节: ")
        for (i in 0 until minOf(16, buffer.capacity())) {
            sb.append(String.format("%02X ", buffer.get(i).toInt() and 0xFF))
        }
        Log.d(TAG, sb.toString())
        
        buffer.rewind()
        return buffer
    }
    
    /**
     * 验证 Buffer 导入导出的一致性
     */
    fun verifyBufferRoundtrip(bitmap: Bitmap): String {
        val sb = StringBuilder()
        sb.append("=== Buffer 往返测试 ===\n")
        
        // 导出
        val buffer1 = ByteBuffer.allocate(bitmap.byteCount)
        buffer1.order(ByteOrder.nativeOrder())
        bitmap.copyPixelsToBuffer(buffer1)
        buffer1.rewind()
        
        // 导入
        val bitmap2 = Bitmap.createBitmap(bitmap.width, bitmap.height, bitmap.config!!)
        bitmap2.copyPixelsFromBuffer(buffer1)
        
        // 再次导出
        val buffer2 = ByteBuffer.allocate(bitmap2.byteCount)
        buffer2.order(ByteOrder.nativeOrder())
        bitmap2.copyPixelsToBuffer(buffer2)
        buffer2.rewind()
        
        // 比较
        var different = false
        for (i in 0 until buffer1.capacity()) {
            if (buffer1.get(i) != buffer2.get(i)) {
                different = true
                sb.append("差异在位置 $i: ${buffer1.get(i)} vs ${buffer2.get(i)}\n")
                if (i > 10) {
                    sb.append("...(省略更多差异)\n")
                    break
                }
            }
        }
        
        if (!different) {
            sb.append("✓ Buffer 数据完全一致\n")
        }
        
        // 像素级比较
        sb.append("\n")
        sb.append(compareBitmaps(bitmap, bitmap2))
        
        return sb.toString()
    }
    
    /**
     * 创建测试图案：彩色梯度
     */
    fun createColorGradientBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r = (x * 255 / width)
                val g = (y * 255 / height)
                val b = ((x + y) * 255 / (width + height))
                
                val color = Color.rgb(r, g, b)
                bitmap.setPixel(x, y, color)
            }
        }
        
        return bitmap
    }
    
    /**
     * 创建测试图案：纯色块
     */
    fun createColorBlocksBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        
        val colors = intArrayOf(
            Color.RED,
            Color.GREEN,
            Color.BLUE,
            Color.YELLOW,
            Color.CYAN,
            Color.MAGENTA,
            Color.WHITE,
            Color.BLACK
        )
        
        val blockWidth = width / 4
        val blockHeight = height / 2
        
        for (i in colors.indices) {
            val blockX = (i % 4) * blockWidth
            val blockY = (i / 4) * blockHeight
            
            for (y in blockY until minOf(blockY + blockHeight, height)) {
                for (x in blockX until minOf(blockX + blockWidth, width)) {
                    bitmap.setPixel(x, y, colors[i])
                }
            }
        }
        
        return bitmap
    }
    
    /**
     * 打印像素阵列的 Hex Dump
     */
    fun hexDumpPixels(bitmap: Bitmap, startX: Int, startY: Int, rows: Int, cols: Int): String {
        val sb = StringBuilder()
        sb.append("=== Hex Dump: ($startX, $startY) ${cols}x${rows} ===\n")
        
        for (y in startY until minOf(startY + rows, bitmap.height)) {
            sb.append(String.format("Row %3d: ", y))
            for (x in startX until minOf(startX + cols, bitmap.width)) {
                val pixel = bitmap.getPixel(x, y)
                sb.append(String.format("%08X ", pixel))
            }
            sb.append("\n")
        }
        
        return sb.toString()
    }
}

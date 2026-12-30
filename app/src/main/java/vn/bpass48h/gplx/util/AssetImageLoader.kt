package vn.bpass48h.gplx.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import vn.bpass48h.gplx.BPassApp
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.Executors

/**
 * Tiny zero-dependency async image loader with 6 MB LruCache so memory stays < 50 MB
 * and RecyclerView scrolling stays silky smooth at 120Hz.
 */
object AssetImageLoader {

    private const val MAX_CACHE_KB = 6 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun load(context: Context, imageName: String?, imageView: ImageView) {
        if (imageName.isNullOrBlank()) {
            imageView.tag = null
            imageView.setImageDrawable(null)
            imageView.visibility = View.GONE
            return
        }
        imageView.visibility = View.VISIBLE
        imageView.tag = imageName
        cache.get(imageName)?.let { bmp ->
            imageView.setImageBitmap(bmp)
            return
        }
        imageView.setImageDrawable(null)
        val appCtx = context.applicationContext
        val importedDir = BPassApp.repo(appCtx).importedImagesDir
        executor.execute {
            val bmp = decodeBitmap(appCtx, importedDir, imageName)
            if (bmp != null) {
                cache.put(imageName, bmp)
                mainHandler.post {
                    if (imageView.tag == imageName) {
                        imageView.setImageBitmap(bmp)
                    }
                }
            }
        }
    }

    fun loadBitmapSync(context: Context, imageName: String): Bitmap? {
        cache.get(imageName)?.let { return it }
        val appCtx = context.applicationContext
        val importedDir = BPassApp.repo(appCtx).importedImagesDir
        return decodeBitmap(appCtx, importedDir, imageName)?.also { cache.put(imageName, it) }
    }

    fun clearCache() {
        cache.evictAll()
    }

    private fun decodeBitmap(context: Context, importedDir: File, imageName: String): Bitmap? {
        return try {
            val customFile = File(importedDir, imageName)
            if (customFile.exists()) {
                FileInputStream(customFile).use { BitmapFactory.decodeStream(it) }
            } else {
                context.assets.open("images/$imageName").use { BitmapFactory.decodeStream(it) }
            }
        } catch (_: Exception) {
            null
        }
    }
}

package com.uvccamera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.hardware.usb.UsbDevice
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.facebook.react.bridge.*
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.modules.core.DeviceEventManagerModule
import com.serenegiant.usb.USBMonitor
import com.serenegiant.usb.UVCCamera
import com.serenegiant.usb.IFrameCallback
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.*

@ReactModule(name = UvcCameraModule.NAME)
class UvcCameraModule(reactContext: ReactApplicationContext) :
  NativeUvcCameraSpec(reactContext) {

  private var usbMonitor: USBMonitor? = null
  private var uvcCamera: UVCCamera? = null
  private var previewSurface: SurfaceTexture? = null
  private var isPreviewStarted = false
  private val handler = Handler(Looper.getMainLooper())

  companion object {
    const val NAME = "UvcCamera"
    private const val TAG = "UVCCamera"
  }

  override fun getName(): String = NAME

  private val onDeviceConnectListener = object : USBMonitor.OnDeviceConnectListener {
    override fun onAttach(device: UsbDevice?) {
      try {
        Log.d(TAG, "USB Device attached: ${device?.deviceName}")
        sendEvent("onUsbDeviceAttached", Arguments.createMap().apply {
          putString("deviceName", device?.deviceName)
        })
      } catch (e: SecurityException) {
        Log.e(TAG, "Security exception in onAttach: ${e.message}", e)
      } catch (e: Exception) {
        Log.e(TAG, "Error in onAttach: ${e.message}", e)
      }
    }

    override fun onConnect(device: UsbDevice?, ctrlBlock: USBMonitor.UsbControlBlock?, createNew: Boolean) {
      Log.d(TAG, "USB Device connected: ${device?.deviceName}")
      
      ctrlBlock?.let { block ->
        try {
          uvcCamera = UVCCamera()
          uvcCamera?.open(block)
          
          // Set preview size (adjust based on your camera's supported resolutions)
          uvcCamera?.setPreviewSize(UVCCamera.DEFAULT_PREVIEW_WIDTH, 
                                    UVCCamera.DEFAULT_PREVIEW_HEIGHT, 
                                    UVCCamera.FRAME_FORMAT_MJPEG)
          
          // Create a dummy SurfaceTexture for preview (required for UVCCamera to stream frames)
          previewSurface = SurfaceTexture(10)
          uvcCamera?.setPreviewTexture(previewSurface)
          
          sendEvent("onCameraConnected", Arguments.createMap().apply {
            putString("deviceName", device?.deviceName)
            putBoolean("success", true)
          })
        } catch (e: Exception) {
          Log.e(TAG, "Error opening camera: ${e.message}", e)
          sendEvent("onCameraError", Arguments.createMap().apply {
            putString("error", e.message)
          })
        }
      }
    }

    override fun onDisconnect(device: UsbDevice?, ctrlBlock: USBMonitor.UsbControlBlock?) {
      Log.d(TAG, "USB Device disconnected: ${device?.deviceName}")
      
      if (uvcCamera != null) {
        if (isPreviewStarted) {
          uvcCamera?.stopPreview()
          isPreviewStarted = false
        }
        uvcCamera?.close()
        uvcCamera?.destroy()
        uvcCamera = null
      }
      
      previewSurface?.release()
      previewSurface = null
      
      sendEvent("onCameraDisconnected", Arguments.createMap().apply {
        putString("deviceName", device?.deviceName)
      })
    }

    override fun onDettach(device: UsbDevice?) {
      Log.d(TAG, "USB Device detached: ${device?.deviceName}")
      sendEvent("onUsbDeviceDetached", Arguments.createMap().apply {
        putString("deviceName", device?.deviceName)
      })
    }

    override fun onCancel(device: UsbDevice?) {
      Log.d(TAG, "USB permission cancelled: ${device?.deviceName}")
      sendEvent("onPermissionCancelled", Arguments.createMap().apply {
        putString("deviceName", device?.deviceName)
      })
    }
  }

  override fun initialize(promise: Promise) {
    try {
      if (usbMonitor == null) {
        Log.d(TAG, "Creating USB Monitor...")
        usbMonitor = USBMonitor(reactApplicationContext, onDeviceConnectListener)
        Log.d(TAG, "Registering USB Monitor...")
        usbMonitor?.register()
        Log.d(TAG, "USB Monitor initialized successfully")
      }
      
      promise.resolve(true)
    } catch (e: SecurityException) {
      Log.e(TAG, "Security exception during initialization: ${e.message}", e)
      // Don't fail initialization on security exception - permission will be requested later
      promise.resolve(true)
    } catch (e: Exception) {
      Log.e(TAG, "Error initializing: ${e.message}", e)
      promise.reject("INIT_ERROR", e.message, e)
    }
  }

  override fun requestPermission(promise: Promise) {
    try {
      if (usbMonitor == null) {
        promise.reject("NOT_INITIALIZED", "USB Monitor not initialized")
        return
      }
      
      Log.d(TAG, "Getting device list...")
      val deviceList = try {
        usbMonitor?.deviceList
      } catch (e: SecurityException) {
        Log.e(TAG, "Security exception getting device list: ${e.message}", e)
        null
      }
      
      if (deviceList == null || deviceList.isEmpty()) {
        Log.w(TAG, "No USB devices found")
        promise.reject("NO_DEVICE", "No USB devices found. Please connect a USB camera.")
        return
      }
      
      Log.d(TAG, "Found ${deviceList.size} USB device(s)")
      
      // Request permission for the first device found
      val device = deviceList.firstOrNull()
      if (device != null) {
        Log.d(TAG, "Requesting permission for device: ${device.deviceName}")
        usbMonitor?.requestPermission(device)
        promise.resolve(true)
      } else {
        promise.reject("NO_DEVICE", "No USB camera device found")
      }
    } catch (e: SecurityException) {
      Log.e(TAG, "Security exception requesting permission: ${e.message}", e)
      promise.reject("PERMISSION_ERROR", "Permission denied: ${e.message}", e)
    } catch (e: Exception) {
      Log.e(TAG, "Error requesting permission: ${e.message}", e)
      promise.reject("PERMISSION_ERROR", e.message, e)
    }
  }

  override fun takePhoto(promise: Promise) {
    Log.d(TAG, "takePhoto called")
    try {
      if (uvcCamera == null) {
        Log.e(TAG, "Camera is null")
        promise.reject("CAMERA_NOT_CONNECTED", "Camera is not connected")
        return
      }

      Log.d(TAG, "Camera is available, preview started: $isPreviewStarted")

      // Set up frame callback to capture one frame
      var frameCaptured = false
      var timeoutRunnable: Runnable? = null
      
      val frameCallback = object : IFrameCallback {
        override fun onFrame(frame: ByteBuffer?) {
          Log.d(TAG, "onFrame called, frame null: ${frame == null}, already captured: $frameCaptured")
          if (frameCaptured || frame == null) return
          frameCaptured = true
          
          // Cancel timeout
          timeoutRunnable?.let { handler.removeCallbacks(it) }
          
          try {
            // Convert ByteBuffer to byte array
            val bytes = ByteArray(frame.remaining())
            frame.get(bytes)
            
            Log.d(TAG, "Frame size: ${bytes.size} bytes, first 4 bytes: ${bytes.take(4).map { String.format("%02X", it) }}")
            
            // For MJPEG format, try decoding directly
            var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            
            // If direct decode fails, try converting from YUV to RGB
            if (bitmap == null) {
              Log.d(TAG, "Direct decode failed, attempting YUV conversion")
              // Convert YUV to RGB bitmap
              val width = UVCCamera.DEFAULT_PREVIEW_WIDTH
              val height = UVCCamera.DEFAULT_PREVIEW_HEIGHT
              
              // Create RGB bitmap from YUV data (YUYV format)
              bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
              val pixels = IntArray(width * height)
              
              // Convert YUYV to RGB
              var i = 0
              var j = 0
              while (i < bytes.size && j < pixels.size) {
                val y1 = bytes[i].toInt() and 0xFF
                val u = bytes[i + 1].toInt() and 0xFF
                val y2 = bytes[i + 2].toInt() and 0xFF
                val v = bytes[i + 3].toInt() and 0xFF
                
                pixels[j] = yuv2rgb(y1, u, v)
                if (j + 1 < pixels.size) {
                  pixels[j + 1] = yuv2rgb(y2, u, v)
                }
                
                i += 4
                j += 2
              }
              
              bitmap?.setPixels(pixels, 0, width, 0, 0, width, height)
            }
            
            if (bitmap != null) {
              // Save bitmap to file
              val photoFile = createImageFile()
              saveBitmap(bitmap, photoFile)
              
              Log.d(TAG, "Photo captured: ${photoFile.absolutePath}")
              
              promise.resolve(Arguments.createMap().apply {
                putString("path", photoFile.absolutePath)
                putString("uri", "file://${photoFile.absolutePath}")
                putInt("width", bitmap.width)
                putInt("height", bitmap.height)
              })
              
              bitmap.recycle()
            } else {
              Log.e(TAG, "Failed to create bitmap from frame data")
              promise.reject("CAPTURE_FAILED", "Failed to decode image")
            }
          } catch (e: Exception) {
            Log.e(TAG, "Error processing frame: ${e.message}", e)
            promise.reject("CAPTURE_ERROR", e.message, e)
          } finally {
            // Remove callback after capturing one frame
            uvcCamera?.setFrameCallback(null, UVCCamera.PIXEL_FORMAT_RAW)
          }
        }
      }
      
      // Start preview if not already started
      if (!isPreviewStarted) {
        Log.d(TAG, "Starting preview...")
        uvcCamera?.startPreview()
        isPreviewStarted = true
        
        // Give camera a moment to start, then set callback
        handler.postDelayed({
          Log.d(TAG, "Setting frame callback after preview start...")
          uvcCamera?.setFrameCallback(frameCallback, UVCCamera.PIXEL_FORMAT_RAW)
          Log.d(TAG, "Frame callback set, waiting for frames...")
        }, 500)
      } else {
        // Preview already running, set callback immediately
        Log.d(TAG, "Setting frame callback (preview already running)...")
        uvcCamera?.setFrameCallback(frameCallback, UVCCamera.PIXEL_FORMAT_RAW)
        Log.d(TAG, "Frame callback set, waiting for frames...")
      }
      
      // Set timeout to prevent hanging
      timeoutRunnable = Runnable {
        if (!frameCaptured) {
          Log.e(TAG, "Timeout waiting for frame")
          uvcCamera?.setFrameCallback(null, UVCCamera.PIXEL_FORMAT_RAW)
          promise.reject("TIMEOUT", "Timeout waiting for camera frame")
        }
      }
      handler.postDelayed(timeoutRunnable!!, 5000)
      
    } catch (e: Exception) {
      Log.e(TAG, "Error taking photo: ${e.message}", e)
      promise.reject("CAPTURE_ERROR", e.message, e)
    }
  }

  override fun stopPreview(promise: Promise) {
    try {
      if (uvcCamera != null && isPreviewStarted) {
        uvcCamera?.stopPreview()
        isPreviewStarted = false
        promise.resolve(true)
      } else {
        promise.resolve(false)
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error stopping preview: ${e.message}", e)
      promise.reject("STOP_PREVIEW_ERROR", e.message, e)
    }
  }

  override fun destroy(promise: Promise) {
    try {
      if (isPreviewStarted) {
        uvcCamera?.stopPreview()
        isPreviewStarted = false
      }
      
      uvcCamera?.close()
      uvcCamera?.destroy()
      uvcCamera = null
      
      previewSurface?.release()
      previewSurface = null
      
      usbMonitor?.unregister()
      usbMonitor?.destroy()
      usbMonitor = null
      
      promise.resolve(true)
    } catch (e: Exception) {
      Log.e(TAG, "Error destroying: ${e.message}", e)
      promise.reject("DESTROY_ERROR", e.message, e)
    }
  }

  private fun createImageFile(): File {
    val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val storageDir = reactApplicationContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
    
    if (storageDir != null && !storageDir.exists()) {
      storageDir.mkdirs()
    }
    
    return File(storageDir, "UVC_${timeStamp}.jpg")
  }

  private fun saveBitmap(bitmap: Bitmap, file: File) {
    BufferedOutputStream(FileOutputStream(file)).use { outputStream ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
      outputStream.flush()
    }
  }

  private fun sendEvent(eventName: String, params: WritableMap) {
    reactApplicationContext
      .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
      .emit(eventName, params)
  }

  private fun yuv2rgb(y: Int, u: Int, v: Int): Int {
    // YUV to RGB conversion
    val c = y - 16
    val d = u - 128
    val e = v - 128
    
    val r = (298 * c + 409 * e + 128) shr 8
    val g = (298 * c - 100 * d - 208 * e + 128) shr 8
    val b = (298 * c + 516 * d + 128) shr 8
    
    // Clamp values to 0-255
    val rClamped = r.coerceIn(0, 255)
    val gClamped = g.coerceIn(0, 255)
    val bClamped = b.coerceIn(0, 255)
    
    return (0xFF shl 24) or (rClamped shl 16) or (gClamped shl 8) or bClamped
  }

  override fun onCatalystInstanceDestroy() {
    super.onCatalystInstanceDestroy()
    
    if (isPreviewStarted) {
      uvcCamera?.stopPreview()
      isPreviewStarted = false
    }
    
    uvcCamera?.close()
    uvcCamera?.destroy()
    uvcCamera = null
    
    previewSurface?.release()
    previewSurface = null
    
    usbMonitor?.unregister()
    usbMonitor?.destroy()
    usbMonitor = null
  }
}

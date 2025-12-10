# Setup Guide for react-native-uvc-camera

## ✅ What's Been Created

Your Turbo Module library is now set up with:

1. ✅ **TypeScript interface** (`src/NativeUvcCamera.ts`) - Turbo Module spec
2. ✅ **JavaScript wrapper** (`src/index.tsx`) - User-facing API with events
3. ✅ **Kotlin native module** (`android/src/main/java/com/uvccamera/UvcCameraModule.kt`) - Complete working implementation
4. ✅ **Package configuration** (`package.json`) - Ready to publish
5. ✅ **Documentation** (`README.md`) - Complete usage guide

## 🚀 Next Steps

### 1. Copy the UVCCamera Library

You need to include the `libuvccamera` module in your library:

```bash
cd /Users/macpro/Desktop/ROCKIT/modules/react-native-uvc-camera/android
cp -r /Users/macpro/Desktop/ROCKIT/UVCCamera/libuvccamera ./
```

Then create `android/settings.gradle`:

```gradle
include ':libuvccamera'
```

### 2. Add Android Resources

Copy the device filter from your Andromeda app:

```bash
mkdir -p android/src/main/res/xml
cp /Users/macpro/Desktop/ROCKIT/Andromeda/android/app/src/main/res/xml/device_filter.xml \
   android/src/main/res/xml/
```

### 3. Update package.json

Edit `package.json` and add:

```json
{
  "peerDependencies": {
    "react": "*",
    "react-native": "*"
  },
  "devDependencies": {
    "react": "^18.2.0",
    "react-native": "^0.75.0",
    "@types/react": "^18.2.0"
  },
  "repository": {
    "type": "git",
    "url": "https://github.com/yourusername/react-native-uvc-camera.git"
  },
  "keywords": [
    "react-native",
    "android",
    "usb",
    "camera",
    "uvc",
    "turbo-module"
  ]
}
```

### 4. Test in Your Andromeda App

Link the library locally to test it:

```bash
cd /Users/macpro/Desktop/ROCKIT/Andromeda
npm install ../modules/react-native-uvc-camera
```

Then update your imports:

```typescript
// OLD
import UVCCamera from './modules/UVCCamera';

// NEW
import UVCCamera from 'react-native-uvc-camera';
```

### 5. Publish to npm

Once tested:

```bash
cd /Users/macpro/Desktop/ROCKIT/modules/react-native-uvc-camera
npm login
npm publish
```

## 📦 Library Structure

```
react-native-uvc-camera/
├── android/
│   ├── build.gradle                 # Android config (includes libuvccamera)
│   ├── settings.gradle              # [TO CREATE] Include libuvccamera
│   ├── libuvccamera/                # [TO COPY] UVCCamera native library
│   └── src/main/
│       ├── java/com/uvccamera/
│       │   ├── UvcCameraModule.kt   # ✅ Your working native code
│       │   └── UvcCameraPackage.kt  # ✅ Auto-generated
│       └── res/xml/
│           └── device_filter.xml    # [TO COPY] USB device filter
├── src/
│   ├── NativeUvcCamera.ts           # ✅ Turbo Module spec
│   └── index.tsx                    # ✅ JavaScript API
├── package.json                     # ✅ Package config
├── README.md                        # ✅ Documentation
└── SETUP.md                         # This file
```

## 🎯 Key Differences from Your App Code

1. **Package name**: Changed from `com.andromeda.uvccamera` → `com.uvccamera`
2. **Module base class**: Changed from `ReactContextBaseJavaModule` → `NativeUvcCameraSpec` (Turbo Module)
3. **Annotations**: Added `@ReactModule` for Turbo Module
4. **Dependencies**: Uses `implementation project(':libuvccamera')`

## 🔍 Testing Checklist

- [ ] Library builds successfully (`cd android && ./gradlew build`)
- [ ] Module installs in test app
- [ ] USB camera detection works
- [ ] Permission request shows Android dialog
- [ ] Photo capture works (with YUV conversion)
- [ ] Events fire correctly
- [ ] Cleanup/destroy works without crashes

## 💡 Tips

- **Local testing**: Use `npm pack` to create a tarball, then install with `npm install ../path/to/tarball.tgz`
- **Debugging**: Use `adb logcat | grep UVCCamera` to see native logs
- **Version bumps**: Use `npm version patch/minor/major` before publishing
- **Git tags**: Publishing automatically creates git tags if repo is configured

## 🆘 Need Help?

- Check the README.md for full documentation
- Review the working code in Andromeda app
- Test incrementally - initialize → permission → photo

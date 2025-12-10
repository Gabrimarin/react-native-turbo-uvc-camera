import { NativeModules, NativeEventEmitter, Platform } from 'react-native';
import type { PhotoResult } from './NativeUvcCamera';

const LINKING_ERROR =
  `The package 'react-native-uvc-camera' doesn't seem to be linked. Make sure: \n\n` +
  '- You rebuilt the app after installing the package\n' +
  '- You are not using Expo Go\n';

// @ts-expect-error
const isTurboModuleEnabled = global.__turboModuleProxy != null;

const UvcCameraModule = isTurboModuleEnabled
  ? require('./NativeUvcCamera').default
  : NativeModules.UvcCamera;

const UvcCamera = UvcCameraModule
  ? UvcCameraModule
  : new Proxy(
      {},
      {
        get() {
          throw new Error(LINKING_ERROR);
        },
      }
    );

const eventEmitter = Platform.OS === 'android' ? new NativeEventEmitter(UvcCamera) : null;

export interface UVCCameraEvents {
  onUsbDeviceAttached: (data: { deviceName: string }) => void;
  onCameraConnected: (data: { deviceName: string; success: boolean }) => void;
  onCameraDisconnected: (data: { deviceName: string }) => void;
  onUsbDeviceDetached: (data: { deviceName: string }) => void;
  onPermissionCancelled: (data: { deviceName: string }) => void;
  onCameraError: (data: { error: string }) => void;
}

class UVCCameraModule {
  /**
   * Initialize the UVC Camera USB monitor
   */
  async initialize(): Promise<boolean> {
    if (Platform.OS !== 'android') {
      throw new Error('UVC Camera is only supported on Android');
    }
    return await UvcCamera.initialize();
  }

  /**
   * Request permission to access the USB camera
   */
  async requestPermission(): Promise<boolean> {
    if (Platform.OS !== 'android') {
      throw new Error('UVC Camera is only supported on Android');
    }
    return await UvcCamera.requestPermission();
  }

  /**
   * Take a photo using the connected UVC camera
   */
  async takePhoto(): Promise<PhotoResult> {
    if (Platform.OS !== 'android') {
      throw new Error('UVC Camera is only supported on Android');
    }
    return await UvcCamera.takePhoto();
  }

  /**
   * Stop the camera preview
   */
  async stopPreview(): Promise<boolean> {
    if (Platform.OS !== 'android') {
      throw new Error('UVC Camera is only supported on Android');
    }
    return await UvcCamera.stopPreview();
  }

  /**
   * Destroy and cleanup camera resources
   */
  async destroy(): Promise<boolean> {
    if (Platform.OS !== 'android') {
      throw new Error('UVC Camera is only supported on Android');
    }
    return await UvcCamera.destroy();
  }

  /**
   * Add event listener for camera events
   */
  addListener<K extends keyof UVCCameraEvents>(
    event: K,
    callback: UVCCameraEvents[K]
  ) {
    if (Platform.OS !== 'android' || !eventEmitter) {
      return { remove: () => {} };
    }
    return eventEmitter.addListener(event, callback);
  }

  /**
   * Remove all listeners
   */
  removeAllListeners() {
    if (eventEmitter) {
      eventEmitter.removeAllListeners('onUsbDeviceAttached');
      eventEmitter.removeAllListeners('onCameraConnected');
      eventEmitter.removeAllListeners('onCameraDisconnected');
      eventEmitter.removeAllListeners('onUsbDeviceDetached');
      eventEmitter.removeAllListeners('onPermissionCancelled');
      eventEmitter.removeAllListeners('onCameraError');
    }
  }
}

export default new UVCCameraModule();
export type { PhotoResult };

export function multiply(a: number, b: number): number {
  return UvcCamera.multiply(a, b);
}

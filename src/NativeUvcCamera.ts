import { TurboModuleRegistry, type TurboModule } from 'react-native';

export interface PhotoResult {
  path: string;
  uri: string;
  width: number;
  height: number;
}

export interface Spec extends TurboModule {
  initialize(): Promise<boolean>;
  requestPermission(): Promise<boolean>;
  takePhoto(): Promise<PhotoResult>;
  stopPreview(): Promise<boolean>;
  destroy(): Promise<boolean>;
}

export default TurboModuleRegistry.getEnforcing<Spec>('UvcCamera');

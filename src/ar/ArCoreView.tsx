import {
  NativeSyntheticEvent,
  requireNativeComponent,
  ViewProps,
} from 'react-native';

/** Phone pose from ARCore: rotation quaternion + position (metres) in a gravity-aligned world frame. */
export type ArPose = {
  qx: number;
  qy: number;
  qz: number;
  qw: number;
  tx: number;
  ty: number;
  tz: number;
};

export type ArStatus = {
  status: 'installing' | 'searching' | 'stopped' | 'tracking' | 'error';
  message: string | null;
};

type Props = ViewProps & {
  onPose?: (event: NativeSyntheticEvent<ArPose>) => void;
  onStatus?: (event: NativeSyntheticEvent<ArStatus>) => void;
};

/** Android only: full-screen ARCore camera feed (android/.../arcore/ArCoreView.kt). */
export const ArCoreView = requireNativeComponent<Props>('ArCoreView');

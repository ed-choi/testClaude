import { useCallback, useEffect, useRef } from 'react';
import {
  Linking,
  NativeSyntheticEvent,
  Platform,
  Pressable,
  StatusBar,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import {
  Camera,
  useCameraDevice,
  useCameraPermission,
} from 'react-native-vision-camera';
import { ArCoreView, ArPose, ArStatus } from './src/ar/ArCoreView';
import { DepthLegend } from './src/ar/DepthLegend';
import { Gimbal, GimbalHandle } from './src/gimbal/Gimbal';

/** Android: ARCore depth map with a three.js gimbal showing the phone's pose. */
function ArScreen() {
  const gimbal = useRef<GimbalHandle>(null);

  const onPose = useCallback((e: NativeSyntheticEvent<ArPose>) => {
    gimbal.current?.setPose(e.nativeEvent);
  }, []);

  const onStatus = useCallback((e: NativeSyntheticEvent<ArStatus>) => {
    const { status, message } = e.nativeEvent;
    gimbal.current?.setStatus(status === 'tracking' ? null : message);
  }, []);

  return (
    <View style={styles.container}>
      <StatusBar hidden />
      <ArCoreView
        style={StyleSheet.absoluteFill}
        onPose={onPose}
        onStatus={onStatus}
      />
      <Gimbal ref={gimbal} style={styles.gimbal} />
      <DepthLegend style={styles.legend} />
    </View>
  );
}

function App() {
  const { hasPermission, requestPermission } = useCameraPermission();
  const device = useCameraDevice('back');

  useEffect(() => {
    if (!hasPermission) {
      requestPermission();
    }
  }, [hasPermission, requestPermission]);

  if (!hasPermission) {
    return (
      <View style={styles.center}>
        <StatusBar hidden />
        <Text style={styles.message}>Camera permission is required.</Text>
        <Pressable style={styles.button} onPress={() => Linking.openSettings()}>
          <Text style={styles.buttonText}>Open Settings</Text>
        </Pressable>
      </View>
    );
  }

  if (Platform.OS === 'android') {
    return <ArScreen />;
  }

  if (device == null) {
    return (
      <View style={styles.center}>
        <StatusBar hidden />
        <Text style={styles.message}>No back camera found.</Text>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <StatusBar hidden />
      <Camera style={StyleSheet.absoluteFill} device={device} isActive />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: 'black',
  },
  gimbal: {
    position: 'absolute',
    top: 24,
    left: 16,
  },
  legend: {
    position: 'absolute',
    bottom: 64,
    left: 16,
  },
  center: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'black',
    padding: 24,
  },
  message: {
    color: 'white',
    fontSize: 16,
    textAlign: 'center',
    marginBottom: 16,
  },
  button: {
    backgroundColor: '#2563eb',
    paddingHorizontal: 20,
    paddingVertical: 12,
    borderRadius: 8,
  },
  buttonText: {
    color: 'white',
    fontSize: 16,
    fontWeight: '600',
  },
});

export default App;

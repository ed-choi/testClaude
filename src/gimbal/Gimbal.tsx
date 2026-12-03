import { ComponentType, Ref, useImperativeHandle, useRef } from 'react';
import { StyleProp, StyleSheet, View, ViewStyle } from 'react-native';
import { WebView as RNWebView } from 'react-native-webview';
import gimbalHtml from './gimbalHtml.generated';

// react-native-webview 14's props type collapses to `never` against RN 0.88's
// types, so describe just the props and ref methods used here.
type WebViewRef = { injectJavaScript: (script: string) => void };
const WebView = RNWebView as unknown as ComponentType<{
  ref?: Ref<WebViewRef>;
  source: { html: string };
  originWhitelist: string[];
  style?: StyleProp<ViewStyle>;
  scrollEnabled?: boolean;
  overScrollMode?: 'always' | 'content' | 'never';
  javaScriptEnabled?: boolean;
}>;

export type GimbalPose = { qx: number; qy: number; qz: number; qw: number };

export type GimbalHandle = {
  setPose: (pose: GimbalPose) => void;
  setStatus: (text: string | null) => void;
};

type Props = {
  ref?: Ref<GimbalHandle>;
  style?: StyleProp<ViewStyle>;
};

/** three.js gimbal rendered in a small transparent WebView. */
export function Gimbal({ ref, style }: Props) {
  const webView = useRef<WebViewRef>(null);

  useImperativeHandle(ref, () => ({
    setPose: ({ qx, qy, qz, qw }) => {
      webView.current?.injectJavaScript(
        `window.setPose&&window.setPose({qx:${qx},qy:${qy},qz:${qz},qw:${qw}});true;`,
      );
    },
    setStatus: text => {
      webView.current?.injectJavaScript(
        `window.setStatus&&window.setStatus(${JSON.stringify(text)});true;`,
      );
    },
  }));

  return (
    <View style={[styles.container, style]} pointerEvents="none">
      <WebView
        ref={webView}
        source={{ html: gimbalHtml }}
        originWhitelist={['*']}
        style={styles.webView}
        scrollEnabled={false}
        overScrollMode="never"
        javaScriptEnabled
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    width: 170,
    height: 190,
    borderRadius: 16,
    overflow: 'hidden',
  },
  webView: {
    flex: 1,
    backgroundColor: 'transparent',
  },
});

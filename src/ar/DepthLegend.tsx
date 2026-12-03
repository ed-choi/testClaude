import { StyleProp, StyleSheet, Text, View, ViewStyle } from 'react-native';

/** Must match MAX_DEPTH_MM / 1000 in android/.../arcore/BackgroundRenderer.kt. */
const MAX_DEPTH_M = 5;
const STEPS = 24;

// Same Turbo polynomial as BackgroundRenderer.kt, so the legend matches the screen.
function turbo(x: number): string {
  const t = Math.min(1, Math.max(0, x));
  const v = [1, t, t * t, t * t * t];
  const w = [v[2] * v[2], v[3] * v[2]];
  const ch = (k4: number[], k2: number[]) => {
    const value =
      v[0] * k4[0] + v[1] * k4[1] + v[2] * k4[2] + v[3] * k4[3] + w[0] * k2[0] + w[1] * k2[1];
    return Math.round(Math.min(1, Math.max(0, value)) * 255);
  };
  const r = ch([0.13572138, 4.6153926, -42.66032258, 132.13108234], [-152.94239396, 59.28637943]);
  const g = ch([0.09140261, 2.19418839, 4.84296658, -14.18503333], [4.27729857, 2.82956604]);
  const b = ch([0.1066733, 12.64194608, -60.58204836, 110.36276771], [-89.90310912, 27.34824973]);
  return `rgb(${r},${g},${b})`;
}

const SWATCHES = Array.from({ length: STEPS }, (_, i) => turbo(1 - i / (STEPS - 1)));

/** Colour scale for the depth view: near (red) → far (blue). */
export function DepthLegend({ style }: { style?: StyleProp<ViewStyle> }) {
  return (
    <View style={[styles.container, style]} pointerEvents="none">
      <View style={styles.bar}>
        {SWATCHES.map(color => (
          <View key={color} style={[styles.swatch, { backgroundColor: color }]} />
        ))}
      </View>
      <View style={styles.labels}>
        <Text style={styles.label}>0 m</Text>
        <Text style={styles.label}>{MAX_DEPTH_M / 2} m</Text>
        <Text style={styles.label}>{MAX_DEPTH_M}+ m</Text>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    width: 220,
    padding: 10,
    borderRadius: 12,
    backgroundColor: 'rgba(15,23,42,0.55)',
  },
  bar: {
    flexDirection: 'row',
    height: 10,
    borderRadius: 5,
    overflow: 'hidden',
  },
  swatch: {
    flex: 1,
  },
  labels: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    marginTop: 4,
  },
  label: {
    color: '#f8fafc',
    fontSize: 11,
    fontWeight: '600',
  },
});

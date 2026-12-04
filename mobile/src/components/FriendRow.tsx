import type { PropsWithChildren } from "react";
import { Image, StyleSheet, Text, View } from "react-native";

import { colors } from "../theme/colors";

export function FriendRow({ alias, children }: PropsWithChildren<{ alias: string }>) {
  return (
    <View style={styles.row}>
      <Image accessible={false} source={require("../../assets/ghosts/fantasma-saluda.png")} style={styles.ghost} />
      <Text style={styles.alias}>{alias}</Text>
      {children}
    </View>
  );
}

const styles = StyleSheet.create({
  row: {
    alignItems: "center",
    backgroundColor: colors.surfaceRaised,
    borderColor: colors.border,
    borderRadius: 13,
    borderWidth: 3,
    boxShadow: `0px 4px 0px ${colors.border}`,
    flexDirection: "row",
    gap: 10,
    minHeight: 64,
    paddingHorizontal: 10,
    paddingVertical: 6,
  },
  ghost: { height: 45, resizeMode: "contain", width: 45 },
  alias: { color: colors.text, flex: 1, fontFamily: "ZenMaruBold", fontSize: 16 },
});

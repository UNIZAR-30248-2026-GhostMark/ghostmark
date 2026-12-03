import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { Image, StyleSheet, Text, View } from "react-native";

import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { colors } from "../theme/colors";
import { bangers } from "../theme/bangers";
import type { RootStackParamList } from "../types/navigation";

type Props = NativeStackScreenProps<RootStackParamList, "OutOfGame">;

/**
 * Lo que ve quien ha abandonado o ha sido expulsado al tocar la partida en Inicio (R12-70, R12-88):
 * sin carta ni feed, y el resultado cuando se cierre.
 */
export function OutOfGameScreen({ navigation, route }: Props) {
  const { game } = route.params;
  const expelled = game.miEstado === "EXPULSADO";
  return <Screen><View style={styles.screen}>
    <Image accessibilityLabel={expelled ? "Fantasma fuera de la partida" : "Fantasma despidiéndose"} source={expelled ? require("../../assets/ghosts/fantasma-fuera.png") : require("../../assets/ghosts/fantasma-chao.png")} style={styles.ghost} />
    <View style={styles.content}>
      <View style={styles.tag}><Text style={styles.tagText}>{expelled ? "Expulsado" : "Abandonada"}</Text></View>
      <Text style={styles.title}>{expelled ? "TE HAN\nEXPULSADO" : "HAS\nABANDONADO"}</Text>
      <Text numberOfLines={2} style={styles.gameName}>{game.nombre}</Text>
      <Text style={styles.detail}>Ya no juegas en esta partida: no tienes carta ni feed. Cuando se cierre, verás aquí el resultado.</Text>
    </View>
    <PrimaryButton onPress={() => navigation.reset({ index: 0, routes: [{ name: "Home" }] })}>VOLVER A MIS PARTIDAS</PrimaryButton>
  </View></Screen>;
}

const styles = StyleSheet.create({
  screen: { flex: 1 },
  ghost: { alignSelf: "center", height: 205, marginTop: 18, resizeMode: "contain", width: 210 },
  content: { alignItems: "center", flex: 1, paddingHorizontal: 24, paddingTop: 10 },
  tag: { backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 8, borderWidth: 1, paddingHorizontal: 12, paddingVertical: 5 },
  tagText: { color: colors.text, fontFamily: "ZenMaruBlack", fontSize: 11 },
  title: { color: colors.text, ...bangers(38), lineHeight: 39, marginTop: 18, textAlign: "center", width: "100%" },
  gameName: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 15, marginTop: 14, textAlign: "center" },
  detail: { color: colors.text, fontFamily: "ZenMaru", fontSize: 14, lineHeight: 20, marginTop: 17, textAlign: "center" },
});

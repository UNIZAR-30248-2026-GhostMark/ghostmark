import { Ionicons } from "@expo/vector-icons";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import * as Clipboard from "expo-clipboard";
import { useState } from "react";
import { Image, Pressable, StyleSheet, Text, useWindowDimensions, View } from "react-native";
import QRCode from "react-native-qrcode-svg";

import { GameWizardHeader } from "../components/GameWizardHeader";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { colors } from "../theme/colors";
import { bangers } from "../theme/bangers";
import type { RootStackParamList } from "../types/navigation";

type Props = NativeStackScreenProps<RootStackParamList, "ShareGame">;

export function ShareGameScreen({ navigation, route }: Props) {
  const { game } = route.params;
  // El enlace es el que devuelve el servidor (OpenAPI, `Partida.enlace`); la app no lo construye.
  const link = game.enlace;
  const [checkedAt, setCheckedAt] = useState(Date.now);
  const deadline = Date.parse(game.inicioEn);
  const canInvite = game.estado === "EN_INSCRIPCION" && deadline > checkedAt;
  const { height, width } = useWindowDimensions();
  // Esta pantalla no necesita desplazamiento: adapta el QR al alto disponible para mostrar
  // código y los dos botones de salida en la primera vista, también en móviles pequeños.
  const qrSize = Math.min(190, Math.max(140, Math.min(width - 150, height - 540)));
  const [message, setMessage] = useState<string>();

  async function copyLink() {
    try {
      const copied = await Clipboard.setStringAsync(link);
      setMessage(copied ? "Enlace copiado." : "No se ha podido copiar. Mantén pulsado el enlace para seleccionarlo.");
    } catch {
      setMessage("No se ha podido copiar. Mantén pulsado el enlace para seleccionarlo.");
    }
  }

  function openFriends() {
    const now = Date.now();
    if (deadline > now) {
      navigation.navigate("InviteFriends", { gameId: game.id, gameName: game.nombre });
    } else {
      setCheckedAt(now);
      setMessage("Solo se puede invitar antes del inicio de la partida.");
    }
  }

  return (
    <Screen>
      <View style={styles.content}>
        <GameWizardHeader label="Compartir" onBack={() => navigation.popToTop()} step={5} />
        <Text style={styles.heading}>¡PARTIDA CREADA!</Text>
        <View style={styles.card}>
          <View accessible accessibilityLabel={`QR de invitación a ${game.nombre}. Enlace: ${link}`} accessibilityRole="image">
            <QRCode value={link} size={qrSize} quietZone={12} color="#000000" backgroundColor="#FFFFFF" />
          </View>
          {/* El código va junto al QR, visible sin desplazar (R11-35). Ocupa todo el ancho de la tarjeta y una sola línea: en Android el ancho se mide sin el espaciado entre letras y el último carácter se cortaba (#257). */}
          <Text accessibilityLabel={`Código de la partida: ${game.codigoInvitacion}`} numberOfLines={1} selectable style={styles.cardCode}>{game.codigoInvitacion}</Text>
          <View style={styles.cardFooter}>
            <Text style={styles.gameName}>{game.nombre}</Text>
            <Image accessible={false} source={require("../../assets/ghosts/fantasma-saluda.png")} style={styles.ghost} />
          </View>
        </View>
        <Text numberOfLines={1} selectable style={styles.link}>{link}</Text>
        {message ? <Text accessibilityLiveRegion="polite" style={styles.message}>{message}</Text> : null}
      </View>
      <View style={styles.actions}>
        <View style={styles.sharingActions}>
          <Pressable accessibilityRole="button" onPress={copyLink} style={({ pressed }) => [styles.copyButton, pressed && styles.pressed]}>
            <Ionicons name="link-outline" size={22} color={colors.text} />
            <Text style={styles.copyLabel}>COPIAR ENLACE</Text>
          </Pressable>
          {canInvite ? (
            <Pressable
              accessibilityRole="button"
              onPress={openFriends}
              style={({ pressed }) => [styles.copyButton, pressed && styles.pressed]}
            >
              <Ionicons name="people-outline" size={22} color={colors.text} />
              <Text style={styles.copyLabel}>INVITAR A AMIGOS</Text>
            </Pressable>
          ) : null}
        </View>
        <PrimaryButton onPress={() => navigation.replace("WaitingRoom", { gameId: game.id, game })}>IR A LA PARTIDA</PrimaryButton>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  content: { flex: 1, paddingBottom: 4 },
  heading: { color: colors.lime, ...bangers(32), marginVertical: 12, textAlign: "center" },
  card: { alignItems: "center", alignSelf: "center", backgroundColor: "#FFFFFF", borderColor: colors.ink, borderRadius: 21, borderWidth: 3, boxShadow: `0px 5px 0px ${colors.ink}`, padding: 8 },
  cardFooter: { alignItems: "center", flexDirection: "row", width: "100%" },
  gameName: { flex: 1, color: colors.ink, ...bangers(20), maxWidth: "100%", paddingHorizontal: 9, paddingBottom: 5, textAlign: "center" },
  ghost: { height: 44, resizeMode: "contain", width: 44 },
  cardCode: { alignSelf: "stretch", color: colors.ink, ...bangers(26), letterSpacing: 1.5, marginTop: 2, textAlign: "center" },
  link: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 11, marginTop: 5, textAlign: "center" },
  message: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 12, textAlign: "center" },
  actions: { gap: 9, paddingTop: 8, paddingBottom: 2 },
  sharingActions: { flexDirection: "row", gap: 8 },
  copyButton: { flex: 1, alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 13, borderWidth: 3, flexDirection: "row", gap: 5, justifyContent: "center", minHeight: 47, paddingHorizontal: 5, paddingVertical: 4 },
  copyLabel: { color: colors.text, flexShrink: 1, ...bangers(18), textAlign: "center" },
  pressed: { opacity: 0.75 },
});

import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useState } from "react";
import { Image, Pressable, StyleSheet, Text, View } from "react-native";

import { ApiError } from "../api/client";
import { getGameByCode } from "../api/game";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { RootStackParamList } from "../types/navigation";
import { dateRange, inviterLabel, memberLabel } from "../utils/gameInvitations";

type Props = NativeStackScreenProps<RootStackParamList, "InvitationDetail">;

export function InvitationDetailScreen({ navigation, route }: Props) {
  const { invitation } = route.params;
  const [joining, setJoining] = useState(false);
  const [error, setError] = useState<string>();

  async function openNorms() {
    setError(undefined);
    setJoining(true);
    try {
      const game = await getGameByCode(invitation.codigoInvitacion);
      if (game.estado !== "EN_INSCRIPCION") {
        setError("Esta partida ya no admite nuevas inscripciones.");
        return;
      }
      navigation.navigate("GameNorms", { code: invitation.codigoInvitacion, game });
    } catch (requestError) {
      setError(requestError instanceof ApiError && requestError.status === 404
        ? "Esta invitación ya no está disponible."
        : "No hemos podido abrir la partida. Comprueba tu conexión e inténtalo de nuevo.");
    } finally { setJoining(false); }
  }

  return <Screen padded={false}><View style={styles.screen}><View pointerEvents="none" style={styles.backPanel} /><View style={styles.card}>
    <View style={styles.greenTop} /><Image source={require("../../assets/ghosts/fantasma-saluda.png")} style={styles.ghost} />
    <View style={styles.content}><Text style={styles.inviter}>{inviterLabel(invitation.aliasInvitante)} te invita a</Text><Text style={styles.name}>{invitation.nombre.toUpperCase()}</Text><Text style={styles.details}>{dateRange(invitation.inicioEn, invitation.finEn)} · {memberLabel(invitation.numInscritos)}</Text>{error ? <Text accessibilityLiveRegion="polite" style={styles.error}>{error}</Text> : null}<Pressable accessibilityRole="button" disabled={joining} onPress={openNorms} style={({ pressed }) => [styles.join, (pressed || joining) && styles.pressed]}><Text style={styles.joinText}>{joining ? "ABRIENDO…" : "UNIRME"}</Text></Pressable><Pressable accessibilityRole="button" onPress={() => navigation.goBack()} style={({ pressed }) => [styles.later, pressed && styles.pressed]}><Text style={styles.laterText}>AHORA NO</Text></Pressable></View>
  </View></View></Screen>;
}

const styles = StyleSheet.create({
  screen: { alignItems: "center", backgroundColor: colors.background, flex: 1, justifyContent: "center", paddingHorizontal: 34 }, backPanel: { backgroundColor: colors.surface, borderColor: colors.surfaceRaised, borderRadius: 25, borderWidth: 3, height: 390, opacity: 0.88, position: "absolute", width: "88%" }, card: { backgroundColor: colors.cream, borderColor: colors.ink, borderRadius: 22, borderWidth: 3, boxShadow: `0px 9px 0px ${colors.border}`, maxWidth: 330, overflow: "visible", width: "100%" }, greenTop: { backgroundColor: colors.lime, borderBottomColor: colors.ink, borderBottomWidth: 3, borderTopLeftRadius: 19, borderTopRightRadius: 19, height: 62 }, ghost: { alignSelf: "center", height: 124, position: "absolute", resizeMode: "contain", top: -62, width: 138 }, content: { alignItems: "center", paddingHorizontal: 20, paddingTop: 39, paddingBottom: 20 }, inviter: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 14, textAlign: "center" }, name: { color: colors.ink, ...bangers(29), lineHeight: 34, marginTop: 6, textAlign: "center" }, details: { color: colors.surfaceRaised, fontFamily: "ZenMaruBold", fontSize: 12, marginTop: 14, textAlign: "center" }, error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 12, lineHeight: 17, marginTop: 12, textAlign: "center" }, join: { alignItems: "center", alignSelf: "stretch", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 13, borderWidth: 3, boxShadow: `0px 5px 0px ${colors.border}`, justifyContent: "center", marginTop: 29, minHeight: 53 }, joinText: { alignSelf: "stretch", color: colors.ink, ...bangers(23), textAlign: "center" }, later: { marginTop: 19, paddingHorizontal: 12, paddingVertical: 4 }, laterText: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 14, textDecorationLine: "underline" }, pressed: { opacity: 0.72, transform: [{ scale: 0.98 }] },
});

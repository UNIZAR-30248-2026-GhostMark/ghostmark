import { Ionicons } from "@expo/vector-icons";
import { useIsFocused } from "@react-navigation/native";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useEffect, useState } from "react";
import { ActivityIndicator, Image, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";

import { getMyInvitations, type GameInvitation } from "../api/game";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { RootStackParamList } from "../types/navigation";

type Props = NativeStackScreenProps<RootStackParamList, "InvitationInbox">;
type LoadState = "loading" | "loaded" | "error";

export function InvitationInboxScreen({ navigation }: Props) {
  const [invitations, setInvitations] = useState<GameInvitation[]>([]);
  const [state, setState] = useState<LoadState>("loading");
  const [attempt, setAttempt] = useState(0);
  const focused = useIsFocused();

  useEffect(() => {
    if (!focused) return undefined;
    let mounted = true;
    void getMyInvitations().then((saved) => {
      if (mounted) { setInvitations(saved); setState("loaded"); }
    }).catch(() => { if (mounted) setState("error"); });
    return () => { mounted = false; };
  }, [attempt, focused]);

  return <Screen padded={false}><View style={styles.screen}>
    <View style={styles.header}><Pressable accessibilityLabel="Volver a partidas" accessibilityRole="button" onPress={() => navigation.goBack()} style={styles.back}><Ionicons color={colors.text} name="arrow-back" size={23} /></Pressable><Text style={styles.title}>INVITACIONES</Text></View>
    {state === "loading" ? <View style={styles.center}><ActivityIndicator color={colors.lime} size="large" /><Text style={styles.loading}>CARGANDO INVITACIONES…</Text></View> : null}
    {state === "error" ? <View style={styles.center}><Text style={styles.error}>No hemos podido cargar tus invitaciones.</Text><PrimaryButton onPress={() => setAttempt((value) => value + 1)}>REINTENTAR</PrimaryButton></View> : null}
    {state === "loaded" && invitations.length === 0 ? <View style={styles.empty}><Image source={require("../../assets/ghosts/fantasma-pensativo.png")} style={styles.emptyGhost} /><Text style={styles.emptyTitle}>NO TIENES INVITACIONES</Text><Text style={styles.emptyText}>Cuando un amigo te invite a una partida, aparecerá aquí.</Text></View> : null}
    {state === "loaded" && invitations.length > 0 ? <ScrollView contentContainerStyle={styles.list} showsVerticalScrollIndicator={false}>{invitations.map((invitation) => <Pressable accessibilityRole="button" key={invitation.id} onPress={() => navigation.navigate("InvitationDetail", { invitation })} style={({ pressed }) => [styles.card, pressed && styles.pressed]}><Image source={require("../../assets/ghosts/fantasma-saluda.png")} style={styles.ghost} /><View style={styles.cardText}><Text style={styles.inviter}>{invitation.aliasInvitante ?? "Alguien"} te invita a</Text><Text numberOfLines={2} style={styles.name}>{invitation.nombre}</Text><Text style={styles.details}>{dateRange(invitation.inicioEn, invitation.finEn)} · {memberLabel(invitation.numInscritos)}</Text></View><Ionicons color={colors.ink} name="chevron-forward" size={25} /></Pressable>)}</ScrollView> : null}
  </View></Screen>;
}

export function dateRange(start: string, end: string) {
  const format = (value: string) => new Date(value).toLocaleDateString("es-ES", { day: "numeric", month: "short" });
  return `${format(start)} – ${format(end)}`;
}

export function memberLabel(count: number) { return `${count} ${count === 1 ? "inscrito" : "inscritos"}`; }

const styles = StyleSheet.create({
  screen: { backgroundColor: colors.background, flex: 1, paddingHorizontal: 24, paddingTop: 14 },
  header: { alignItems: "center", flexDirection: "row", gap: 15 }, back: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 13, borderWidth: 2, height: 43, justifyContent: "center", width: 43 }, title: { color: colors.text, ...bangers(29) },
  center: { alignItems: "center", flex: 1, gap: 18, justifyContent: "center", paddingHorizontal: 28 }, loading: { color: colors.text, ...bangers(22), textAlign: "center" }, error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 15, textAlign: "center" },
  empty: { alignItems: "center", backgroundColor: colors.surface, borderColor: colors.border, borderRadius: 20, borderWidth: 3, marginTop: 42, paddingHorizontal: 24, paddingVertical: 28 }, emptyGhost: { height: 138, resizeMode: "contain", width: 160 }, emptyTitle: { color: colors.text, ...bangers(24), marginTop: 10, textAlign: "center" }, emptyText: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 14, lineHeight: 20, marginTop: 7, textAlign: "center" },
  list: { gap: 19, paddingBottom: 32, paddingTop: 30 }, card: { alignItems: "center", backgroundColor: colors.limePale, borderColor: colors.ink, borderRadius: 17, borderWidth: 3, boxShadow: `0px 7px 0px ${colors.border}`, flexDirection: "row", minHeight: 115, paddingHorizontal: 12, paddingVertical: 12 }, ghost: { height: 76, resizeMode: "contain", width: 72 }, cardText: { flex: 1, paddingHorizontal: 9 }, inviter: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 14 }, name: { color: colors.ink, ...bangers(23), lineHeight: 28, marginTop: 3 }, details: { color: colors.surface, fontFamily: "ZenMaru", fontSize: 12, marginTop: 6 }, pressed: { opacity: 0.78, transform: [{ scale: 0.98 }] },
});

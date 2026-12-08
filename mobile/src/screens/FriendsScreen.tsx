import { Ionicons } from "@expo/vector-icons";
import { useIsFocused } from "@react-navigation/native";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useEffect, useRef, useState } from "react";
import { ActivityIndicator, Image, Keyboard, KeyboardAvoidingView, Platform, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";

import { getMyInvitations, type GameInvitation } from "../api/game";
import { FriendsList } from "../components/FriendsList";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { RootStackParamList } from "../types/navigation";
import { dateRange, inviterLabel, memberLabel } from "../utils/gameInvitations";

type Props = NativeStackScreenProps<RootStackParamList, "Friends">;
type LoadState = "loading" | "loaded" | "error";

export function FriendsScreen({ navigation }: Props) {
  const [invitations, setInvitations] = useState<GameInvitation[]>([]);
  const [state, setState] = useState<LoadState>("loading");
  const [attempt, setAttempt] = useState(0);
  const [later, setLater] = useState<string[]>([]);
  const focused = useIsFocused();
  const [adding, setAdding] = useState(false);
  const [keyboardVisible, setKeyboardVisible] = useState(false);
  const scroll = useRef<ScrollView>(null);

  useEffect(() => {
    // El foco llega antes de que Android termine de abrir el teclado. Esperamos al evento
    // nativo y desplazamos entonces el formulario, para que el alias nunca quede detrás.
    const event = Platform.OS === "ios" ? "keyboardWillShow" : "keyboardDidShow";
    const hideEvent = Platform.OS === "ios" ? "keyboardWillHide" : "keyboardDidHide";
    const show = Keyboard.addListener(event, () => { setKeyboardVisible(true); setTimeout(() => scroll.current?.scrollToEnd({ animated: true }), 0); });
    const hide = Keyboard.addListener(hideEvent, () => setKeyboardVisible(false));
    return () => { show.remove(); hide.remove(); };
  }, []);

  function revealFriendForm() {
    // En Android el teclado no desplaza un ScrollView por sí solo. Al abrir o enfocar el
    // formulario llevamos el final de la lista a la zona visible, encima del teclado.
    setTimeout(() => scroll.current?.scrollToEnd({ animated: true }), 0);
  }

  useEffect(() => {
    if (!focused) return undefined;
    let mounted = true;
    void getMyInvitations().then((saved) => {
      if (mounted) { setInvitations(saved); setState("loaded"); }
    }).catch(() => { if (mounted) setState("error"); });
    return () => { mounted = false; };
  }, [attempt, focused]);

  function retry() {
    setState("loading");
    setAttempt((value) => value + 1);
  }

  function toggleLater(id: string) {
    setLater((ids) => ids.includes(id) ? ids.filter((value) => value !== id) : [...ids, id]);
  }

  return <Screen padded={false}><KeyboardAvoidingView behavior={Platform.OS === "ios" ? "padding" : "height"} style={styles.screen}><ScrollView contentContainerStyle={[styles.content, adding && styles.contentWithKeyboard]} keyboardDismissMode="interactive" keyboardShouldPersistTaps="handled" onContentSizeChange={() => { if (adding) setTimeout(() => scroll.current?.scrollToEnd({ animated: true }), 0); }} ref={scroll} showsVerticalScrollIndicator={false}>
    <View style={styles.header}><Text style={styles.title}>AMIGOS</Text><Pressable accessibilityRole="button" onPress={() => { const next = !adding; setAdding(next); if (next) revealFriendForm(); }} style={({ pressed }) => [styles.add, pressed && styles.pressed]}><Ionicons color={colors.ink} name={adding ? "close" : "person-add-outline"} size={18} /><Text style={styles.addLabel}>{adding ? "CANCELAR" : "AÑADIR"}</Text></Pressable></View>
    {state === "loading" ? <View style={styles.center}><ActivityIndicator color={colors.lime} size="large" /><Text style={styles.loading}>CARGANDO INVITACIONES…</Text></View> : null}
    {state === "error" ? <View style={styles.center}><Text style={styles.error}>No hemos podido cargar tus invitaciones.</Text><PrimaryButton onPress={retry}>REINTENTAR</PrimaryButton></View> : null}
    {state === "loaded" && invitations.length === 0 ? <View style={styles.empty}><Image source={require("../../assets/ghosts/fantasma-pensativo.png")} style={styles.emptyGhost} /><Text style={styles.emptyTitle}>NO TIENES INVITACIONES</Text><Text style={styles.emptyText}>Cuando un amigo te invite a una partida, aparecerá aquí.</Text></View> : null}
    {state === "loaded" ? invitations.map((invitation) => later.includes(invitation.id)
      ? <Pressable accessibilityLabel={`Ver la invitación a ${invitation.nombre}`} accessibilityRole="button" key={invitation.id} onPress={() => toggleLater(invitation.id)} style={({ pressed }) => [styles.folded, pressed && styles.pressed]}><Text numberOfLines={1} style={styles.foldedText}>{invitation.nombre} · pendiente</Text><Ionicons color={colors.ink} name="chevron-down" size={20} /></Pressable>
      : <View key={invitation.id} style={styles.card}><Image source={require("../../assets/ghosts/fantasma-saluda.png")} style={styles.ghost} /><View style={styles.cardText}><Text style={styles.invite}>{inviterLabel(invitation.aliasInvitante)} te invita a {invitation.nombre}</Text><Text style={styles.details}>{dateRange(invitation.inicioEn, invitation.finEn)} · {memberLabel(invitation.numInscritos)}</Text><View style={styles.buttons}><Pressable accessibilityRole="button" onPress={() => navigation.navigate("InvitationDetail", { invitation })} style={({ pressed }) => [styles.join, pressed && styles.pressed]}><Text style={styles.joinText}>UNIRME</Text></Pressable><Pressable accessibilityRole="button" onPress={() => toggleLater(invitation.id)} style={({ pressed }) => [styles.later, pressed && styles.pressed]}><Text style={styles.laterText}>MÁS TARDE</Text></Pressable></View></View></View>) : null}
    {focused ? <FriendsList formOpen={adding} onFormOpenChange={setAdding} onInputFocus={revealFriendForm} /> : null}
  </ScrollView>{!keyboardVisible ? <BottomBar navigation={navigation} /> : null}</KeyboardAvoidingView></Screen>;
}

function BottomBar({ navigation }: Pick<Props, "navigation">) { return <View style={styles.bottomBar}><Pressable accessibilityRole="button" onPress={() => navigation.navigate("Home")} style={({ pressed }) => [styles.navItem, pressed && styles.pressed]}><Ionicons color={colors.textMuted} name="game-controller-outline" size={19} /><Text style={styles.navText}>Partidas</Text></Pressable><View style={[styles.navItem, styles.navActive]}><Ionicons color={colors.ink} name="people-outline" size={19} /><Text style={[styles.navText, styles.navTextActive]}>Amigos</Text></View><Pressable accessibilityRole="button" onPress={() => navigation.navigate("Profile")} style={({ pressed }) => [styles.navItem, pressed && styles.pressed]}><Ionicons color={colors.textMuted} name="person-circle-outline" size={20} /><Text style={styles.navText}>Perfil</Text></Pressable></View>; }

const styles = StyleSheet.create({
  screen: { backgroundColor: colors.background, flex: 1 }, content: { gap: 16, paddingBottom: 24, paddingHorizontal: 24, paddingTop: 16 }, contentWithKeyboard: { paddingBottom: 28 }, header: { alignItems: "center", flexDirection: "row", justifyContent: "space-between" }, title: { color: colors.text, ...bangers(34), letterSpacing: 0.5 }, add: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 11, borderWidth: 2, flexDirection: "row", gap: 7, minHeight: 44, paddingHorizontal: 10 }, addLabel: { color: colors.ink, ...bangers(18) },
  center: { alignItems: "center", gap: 18, justifyContent: "center", paddingHorizontal: 28, paddingTop: 60 }, loading: { color: colors.text, ...bangers(22), textAlign: "center" }, error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 15, textAlign: "center" },
  empty: { alignItems: "center", backgroundColor: colors.surface, borderColor: colors.border, borderRadius: 20, borderWidth: 3, paddingHorizontal: 24, paddingVertical: 28 }, emptyGhost: { height: 138, resizeMode: "contain", width: 160 }, emptyTitle: { color: colors.text, ...bangers(24), marginTop: 10, textAlign: "center" }, emptyText: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 14, lineHeight: 20, marginTop: 7, textAlign: "center" },
  card: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 17, borderWidth: 3, boxShadow: `0px 6px 0px ${colors.border}`, flexDirection: "row", paddingHorizontal: 10, paddingVertical: 14 }, ghost: { height: 80, resizeMode: "contain", width: 70 }, cardText: { flex: 1, paddingLeft: 8 }, invite: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 14, lineHeight: 19 }, details: { color: colors.ink, fontFamily: "ZenMaru", fontSize: 12, marginTop: 4 },
  buttons: { flexDirection: "row", gap: 8, marginTop: 10 }, join: { alignItems: "center", backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 11, borderWidth: 2, flex: 1, justifyContent: "center", minHeight: 40 }, joinText: { color: colors.ink, ...bangers(18) }, later: { alignItems: "center", borderColor: colors.ink, borderRadius: 11, borderWidth: 2, flex: 1, justifyContent: "center", minHeight: 40 }, laterText: { color: colors.ink, ...bangers(18) },
  folded: { alignItems: "center", backgroundColor: colors.limePale, borderColor: colors.ink, borderRadius: 13, borderWidth: 2, flexDirection: "row", justifyContent: "space-between", minHeight: 46, paddingHorizontal: 14 }, foldedText: { color: colors.ink, flex: 1, fontFamily: "ZenMaruBold", fontSize: 13 },
  bottomBar: { backgroundColor: colors.surface, flexDirection: "row", paddingBottom: 10, paddingHorizontal: 10, paddingTop: 9 }, navItem: { alignItems: "center", borderRadius: 14, flex: 1, flexDirection: "row", gap: 7, justifyContent: "center", minHeight: 46 }, navActive: { backgroundColor: colors.lime }, navText: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 13 }, navTextActive: { color: colors.ink }, pressed: { opacity: 0.78, transform: [{ scale: 0.98 }] },
});

import { Ionicons } from "@expo/vector-icons";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useState } from "react";
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";

import { ApiError } from "../api/client";
import { inviteFriends } from "../api/friends";
import { FriendRow } from "../components/FriendRow";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { useFriends } from "../hooks/useFriends";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { RootStackParamList } from "../types/navigation";

type Props = NativeStackScreenProps<RootStackParamList, "InviteFriends">;

const MAX_INVITEES = 100;

export function InviteFriendsScreen({ navigation, route }: Props) {
  const { gameId, gameName } = route.params;
  const { friends, status, reload } = useFriends();
  const [selected, setSelected] = useState<string[]>([]);
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string>();

  function toggle(alias: string) {
    setSent(false);
    setError(undefined);
    setSelected((items) => {
      if (items.includes(alias)) return items.filter((item) => item !== alias);
      return items.length < MAX_INVITEES ? [...items, alias] : items;
    });
  }

  async function send() {
    if (status !== "loaded" || selected.length === 0 || sending) return;
    setSending(true);
    setError(undefined);
    try {
      await inviteFriends(gameId, selected);
      setSelected([]);
      setSent(true);
    } catch (requestError) {
      setError(requestError instanceof ApiError ? requestError.message : "No hemos podido enviar las invitaciones. Inténtalo de nuevo.");
      if (requestError instanceof ApiError && requestError.code === "NO_ES_AMIGO") {
        setSelected([]);
        reload();
      }
    } finally {
      setSending(false);
    }
  }

  return (
    <Screen>
      <View style={styles.header}>
        <Pressable accessibilityLabel="Volver" accessibilityRole="button" onPress={() => navigation.goBack()} style={styles.back}>
          <Ionicons color={colors.text} name="arrow-back" size={22} />
        </Pressable>
        <Text accessibilityRole="header" style={styles.title}>INVITAR AMIGOS</Text>
      </View>
      <Text style={styles.description}>Les llegará una invitación a <Text style={styles.gameName}>{gameName}</Text>.</Text>
      <ScrollView contentContainerStyle={styles.list} style={styles.scroll}>
        {status === "loading" ? <ActivityIndicator accessibilityLabel="Cargando amigos" color={colors.lime} /> : null}
        {status === "error" ? (
          <View style={styles.list}>
            <Text accessibilityLiveRegion="polite" style={styles.error}>No hemos podido cargar tus amigos.</Text>
            <PrimaryButton onPress={reload}>REINTENTAR</PrimaryButton>
          </View>
        ) : null}
        {status === "loaded" && friends.length === 0 ? <Text style={styles.description}>Añade amigos desde la pestaña Amigos para poder invitarlos.</Text> : null}
        {status === "loaded" ? friends.map(({ alias }) => {
          const checked = selected.includes(alias);
          const disabled = sending || (!checked && selected.length >= MAX_INVITEES);
          return (
            <Pressable
              accessibilityLabel={alias}
              accessibilityRole="checkbox"
              accessibilityState={{ checked, disabled }}
              disabled={disabled}
              key={alias}
              onPress={() => toggle(alias)}
              style={({ pressed }) => (pressed || disabled) && styles.muted}
            >
              <FriendRow alias={alias}>
                <View style={[styles.checkbox, checked && styles.checked]}>
                  {checked ? <Ionicons color={colors.ink} name="checkmark" size={20} /> : null}
                </View>
              </FriendRow>
            </Pressable>
          );
        }) : null}
      </ScrollView>
      <View style={styles.footer}>
        {error ? <Text accessibilityLiveRegion="polite" style={styles.error}>{error}</Text> : null}
        {sent ? <Text accessibilityLiveRegion="polite" style={styles.success}>Invitaciones enviadas.</Text> : null}
        {selected.length === MAX_INVITEES ? <Text style={styles.description}>Puedes invitar hasta 100 amigos por envío.</Text> : null}
        <PrimaryButton disabled={status !== "loaded" || selected.length === 0 || sending} onPress={send}>
          {sending ? "ENVIANDO…" : "ENVIAR INVITACIONES"}
        </PrimaryButton>
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  header: { alignItems: "center", flexDirection: "row", gap: 12, marginBottom: 16 },
  back: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 2, height: 44, justifyContent: "center", width: 44 },
  title: { color: colors.text, flex: 1, ...bangers(30) },
  description: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 15 },
  gameName: { color: colors.text, fontFamily: "ZenMaruBold" },
  scroll: { flex: 1, marginTop: 16 },
  list: { gap: 12, paddingBottom: 10 },
  checkbox: { alignItems: "center", backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 7, borderWidth: 2, height: 28, justifyContent: "center", width: 28 },
  checked: { backgroundColor: colors.lime },
  muted: { opacity: 0.65 },
  footer: { gap: 10, paddingTop: 8 },
  error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 14 },
  success: { color: colors.lime, fontFamily: "ZenMaruBold", fontSize: 14 },
});

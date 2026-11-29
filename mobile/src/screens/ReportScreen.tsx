import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useEffect, useState } from "react";
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from "react-native";

import { getCurrentAccount } from "../api/auth";
import { ApiError } from "../api/client";
import { getMyMissionCard, sendReport } from "../api/game";
import { getPlayers } from "../api/inscription";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { ReportType } from "../types/game";
import type { Player } from "../types/inscription";
import type { RootStackParamList } from "../types/navigation";
import { REPORT_MAX_LENGTH, reportablePlayers, reportProblem } from "../utils/report";

type Props = NativeStackScreenProps<RootStackParamList, "Report">;

export function ReportScreen({ navigation, route }: Props) {
  const { gameId } = route.params;
  const [players, setPlayers] = useState<Player[]>();
  const [mission, setMission] = useState<string | null>(null);
  const [tipo, setTipo] = useState<ReportType>();
  const [playerId, setPlayerId] = useState<string>();
  const [text, setText] = useState("");
  const [error, setError] = useState<string>();
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);

  useEffect(() => {
    let active = true;
    // Sin carta (eliminado, fuera de la partida o único vivo) no hay misión que reportar: solo a un jugador (R12-73).
    void Promise.all([getPlayers(gameId), getMyMissionCard(gameId).then((card) => card.mision).catch(() => null)]).then(([members, currentMission]) => {
      if (!active) return;
      setPlayers(reportablePlayers(members, getCurrentAccount()?.alias));
      setMission(currentMission);
    }).catch((requestError: unknown) => {
      if (active) setError(requestError instanceof ApiError ? requestError.message : "No hemos podido cargar la partida. Inténtalo de nuevo.");
    });
    return () => { active = false; };
  }, [gameId]);

  async function submit() {
    const problem = reportProblem(tipo, playerId, text);
    if (problem || !tipo) { setError(problem); return; }
    setSending(true); setError(undefined);
    try {
      await sendReport(gameId, tipo, text.trim(), tipo === "JUGADOR" ? playerId : undefined);
      setSent(true);
    } catch (requestError) {
      setError(requestError instanceof ApiError ? requestError.message : "No hemos podido enviar el reporte. Inténtalo de nuevo.");
    } finally { setSending(false); }
  }

  if (sent) {
    return <Screen><View style={styles.screen}><Text style={styles.title}>REPORTE ENVIADO</Text><Text style={styles.body}>El máster lo verá en «Tareas de máster». Tu misión no cambia.</Text><View style={styles.action}><PrimaryButton onPress={() => navigation.goBack()}>VOLVER A LA PARTIDA</PrimaryButton></View></View></Screen>;
  }

  return <Screen><ScrollView contentContainerStyle={styles.screen} keyboardShouldPersistTaps="handled">
    <Pressable accessibilityLabel="Volver" accessibilityRole="button" onPress={() => navigation.goBack()} style={styles.back}><Text style={styles.backText}>←</Text></Pressable>
    <Text style={styles.title}>REPORTAR</Text>
    <Text style={styles.body}>Le llega al máster de la partida, que decide qué hacer.</Text>
    {!players && !error ? <ActivityIndicator color={colors.lime} size="large" style={styles.loading} /> : null}
    {players ? <>
      <View style={styles.options}>
        <Option disabled={!mission} label="MI MISIÓN" onPress={() => { setTipo("MISION"); setPlayerId(undefined); setError(undefined); }} selected={tipo === "MISION"} />
        <Option disabled={!players.length} label="UN JUGADOR" onPress={() => { setTipo("JUGADOR"); setError(undefined); }} selected={tipo === "JUGADOR"} />
      </View>
      {!mission ? <Text style={styles.hint}>Ahora no tienes misión: solo puedes reportar a un jugador.</Text> : null}
      {tipo === "MISION" && mission ? <View style={styles.mission}><Text style={styles.missionLabel}>Tu misión</Text><Text style={styles.missionText}>{mission}</Text></View> : null}
      {tipo === "JUGADOR" ? <View style={styles.players}>{players.map((player) => <Pressable accessibilityRole="radio" accessibilityState={{ selected: playerId === player.id }} key={player.id} onPress={() => { setPlayerId(player.id); setError(undefined); }} style={[styles.player, playerId === player.id && styles.playerSelected]}><Text numberOfLines={1} style={[styles.playerName, playerId === player.id && styles.playerNameSelected]}>{player.alias ?? "Cuenta eliminada"}</Text></Pressable>)}</View> : null}
      {tipo ? <><TextInput accessibilityLabel="Qué ha pasado" maxLength={REPORT_MAX_LENGTH} multiline onChangeText={setText} placeholder={tipo === "MISION" ? "La misión pide entrar en un aula con clase." : "Se ríe de los que elimina en el grupo de clase."} placeholderTextColor={colors.textMuted} style={styles.input} textAlignVertical="top" value={text} /><Text style={styles.counter}>{text.length}/{REPORT_MAX_LENGTH}</Text></> : null}
    </> : null}
    {error ? <Text accessibilityLiveRegion="polite" style={styles.error}>{error}</Text> : null}
    {players ? <View style={styles.action}><PrimaryButton disabled={sending} onPress={() => void submit()}>{sending ? "ENVIANDO…" : "ENVIAR REPORTE"}</PrimaryButton></View> : null}
  </ScrollView></Screen>;
}

function Option({ disabled, label, onPress, selected }: { disabled: boolean; label: string; onPress: () => void; selected: boolean }) {
  return <Pressable accessibilityRole="radio" accessibilityState={{ disabled, selected }} disabled={disabled} onPress={onPress} style={[styles.option, selected && styles.optionSelected, disabled && styles.optionDisabled]}><Text style={[styles.optionText, selected && styles.optionTextSelected]}>{label}</Text></Pressable>;
}

const styles = StyleSheet.create({
  screen: { flexGrow: 1, paddingBottom: 8 }, back: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 3, height: 45, justifyContent: "center", width: 45 }, backText: { color: colors.text, fontSize: 30, lineHeight: 32 },
  title: { color: colors.text, ...bangers(37), lineHeight: 43, marginTop: 22, textAlign: "center" }, body: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 15, lineHeight: 22, marginTop: 12, textAlign: "center" }, loading: { marginTop: 50 },
  options: { flexDirection: "row", gap: 10, marginTop: 24 }, option: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 3, flex: 1, justifyContent: "center", minHeight: 52 }, optionSelected: { backgroundColor: colors.lime, borderColor: colors.ink }, optionDisabled: { opacity: 0.45 }, optionText: { color: colors.text, ...bangers(19) }, optionTextSelected: { color: colors.ink },
  hint: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 12, marginTop: 9, textAlign: "center" },
  mission: { backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 14, borderWidth: 3, marginTop: 16, padding: 13 }, missionLabel: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11 }, missionText: { color: colors.ink, ...bangers(20), lineHeight: 26, marginTop: 4 },
  players: { gap: 7, marginTop: 16 }, player: { backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 11, borderWidth: 3, justifyContent: "center", minHeight: 48, paddingHorizontal: 13 }, playerSelected: { backgroundColor: colors.lime, borderColor: colors.ink }, playerName: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 14 }, playerNameSelected: { color: colors.ink },
  input: { backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 15, borderWidth: 3, color: colors.ink, fontFamily: "ZenMaru", fontSize: 16, height: 140, marginTop: 18, padding: 15 }, counter: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 12, marginTop: 6, textAlign: "right" },
  error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 13, marginTop: 16, textAlign: "center" }, action: { marginTop: "auto", paddingTop: 18 },
});

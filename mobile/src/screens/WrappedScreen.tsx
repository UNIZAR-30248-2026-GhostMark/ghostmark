import { Ionicons } from "@expo/vector-icons";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import * as Sharing from "expo-sharing";
import { useEffect, useRef, useState } from "react";
import { ActivityIndicator, Alert, Image, Pressable, StyleSheet, Text, View } from "react-native";
import { captureRef } from "react-native-view-shot";

import { getWrapped } from "../api/game";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { Wrapped } from "../types/game";
import type { RootStackParamList } from "../types/navigation";

type Props = NativeStackScreenProps<RootStackParamList, "Wrapped">;
type Kind = "winner" | "quick" | "mission" | "fact" | "stats";
type Story = { background: string; ghost: number; heading: string; kind: Kind; main: string; sub: string };

const ghost = {
  winner: require("../../assets/ghosts/fantasma-ganador.png"), quick: require("../../assets/ghosts/fantasma-asustado.png"),
  mission: require("../../assets/ghosts/fantasma-pensativo.png"), fact: require("../../assets/ghosts/fantasma-dormido.png"), stats: require("../../assets/ghosts/fantasma-saluda.png"),
};

export function WrappedScreen({ navigation, route }: Props) {
  const [wrapped, setWrapped] = useState<Wrapped>();
  const [error, setError] = useState<string>();
  const [index, setIndex] = useState(0);
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let active = true;
    void getWrapped(route.params.gameId).then((data) => {
      if (active) { setWrapped(data); setError(undefined); setIndex(0); }
    }).catch((reason: unknown) => {
      if (active) setError(reason instanceof Error ? reason.message : "No hemos podido cargar tu Wrapped.");
    });
    return () => { active = false; };
  }, [attempt, route.params.gameId]);
  if (error) return <Screen><View style={styles.center}><Text accessibilityLiveRegion="polite" style={styles.error}>{error}</Text><PrimaryButton onPress={() => { setError(undefined); setAttempt((value) => value + 1); }}>REINTENTAR</PrimaryButton><Pressable accessibilityRole="button" onPress={() => navigation.goBack()}><Text style={styles.back}>Volver a la partida</Text></Pressable></View></Screen>;
  if (!wrapped) return <Screen><View style={styles.center}><ActivityIndicator accessibilityLabel="Cargando Wrapped" color={colors.lime} size="large" /><Text style={styles.loading}>PREPARANDO TU WRAPPED…</Text></View></Screen>;
  const stories = toStories(wrapped);
  if (index >= stories.length) return <Final navigation={navigation} wrapped={wrapped} count={stories.length + 1} />;
  const story = stories[index]!;
  const light = story.kind === "stats";
  return <Screen padded={false}><Pressable accessibilityHint="Toca para seguir a la siguiente historia" accessibilityLabel="Siguiente historia del Wrapped" accessibilityRole="button" onPress={() => setIndex((value) => value + 1)} style={[styles.story, { backgroundColor: story.background }]}><Progress count={stories.length + 1} current={index} light={light} /><Text style={[styles.wrappedTitle, light && styles.lightText]}>GHOSTMARK WRAPPED</Text>{story.kind === "stats" ? <Stats story={story} /> : <><View style={[styles.copy, story.kind === "winner" && styles.winnerCopy]}><Text style={[styles.heading, story.kind === "winner" && styles.centered]}>{story.heading}</Text>{story.kind === "mission" ? <View style={styles.missionCard}><Text style={styles.missionTag}>Misión</Text><Text style={styles.missionText}>{story.main}</Text></View> : <Text style={[styles.main, story.kind === "winner" && styles.centered]}>{story.main}</Text>}<Text style={[styles.sub, story.kind === "winner" && styles.centered]}>{story.sub}</Text></View><Image source={story.ghost} style={[styles.storyGhost, story.kind === "winner" && styles.winnerGhost, story.kind === "quick" && styles.quickGhost]} /></>}{story.kind === "winner" ? <Text style={styles.tap}>Toca para seguir</Text> : null}</Pressable></Screen>;
}

function toStories(wrapped: Wrapped) {
  const winners = wrapped.resultado.aliasGanadores.map(alias).join(" y ");
  const stories: Story[] = [{ background: "#ECF9C7", ghost: ghost.winner, heading: wrapped.resultado.tipo === "EMPATE" ? "Empatan la partida" : "Gana la partida", kind: "winner", main: wrapped.resultado.tipo === "EMPATE" ? "EMPATE" : winners.toUpperCase(), sub: wrapped.resultado.tipo === "EMPATE" ? winners : `${wrapped.resultado.eliminaciones} ${wrapped.resultado.eliminaciones === 1 ? "eliminación" : "eliminaciones"}` }];
  if (wrapped.masRapida) stories.push({ background: colors.coral, ghost: ghost.quick, heading: "La eliminación más rápida", kind: "quick", main: duration(wrapped.masRapida.segundos), sub: `${alias(wrapped.masRapida.aliasCazador)} cazó a ${alias(wrapped.masRapida.aliasVictima)} después de recibir su carta.` });
  if (wrapped.misionMasDificil) stories.push({ background: "#D9C8FF", ghost: ghost.mission, heading: "La misión más difícil", kind: "mission", main: wrapped.misionMasDificil.texto.toUpperCase(), sub: `Salió ${wrapped.misionMasDificil.veces} ${wrapped.misionMasDificil.veces === 1 ? "vez" : "veces"} y nadie la consiguió.` });
  if (wrapped.datoCurioso) stories.push({ background: colors.lime, ghost: ghost.fact, heading: "Dato curioso", kind: "fact", main: `${wrapped.datoCurioso.porcentaje}%`, sub: `de las eliminaciones fueron entre las ${wrapped.datoCurioso.desde} y las ${wrapped.datoCurioso.hasta}.` });
  if (wrapped.misCifras) stories.push({ background: "#813AC0", ghost: ghost.stats, heading: "TUS CIFRAS", kind: "stats", main: "", sub: [wrapped.misCifras.puesto, wrapped.numJugadores, wrapped.misCifras.eliminaciones, wrapped.misCifras.segundosVivo, wrapped.misCifras.misiones.length].join("|") });
  return stories;
}

function alias(value: string | null) { return value ?? "cuenta eliminada"; }
function duration(seconds: number) { return seconds < 60 ? `${seconds} S` : `${Math.floor(seconds / 60)} MIN`; }
function Progress({ count, current, light }: { count: number; current: number; light: boolean }) { return <View style={styles.progress}>{Array.from({ length: count }).map((_, value) => <View key={value} style={[styles.segment, light ? (value <= current ? styles.lightOn : styles.lightOff) : value <= current && styles.darkOn]} />)}</View>; }
function Stat({ main, label, color }: { main: string; label: string; color: string }) { return <View style={[styles.stat, { backgroundColor: color }]}><Text style={styles.statMain}>{main}</Text><Text style={styles.statLabel}>{label}</Text></View>; }
function Stats({ story }: { story: Story }) { const [place, total, kills, seconds, missions] = story.sub.split("|"); return <><Text style={styles.statsTitle}>{story.heading}</Text><View style={styles.stats}><Stat main={place ?? ""} label={`puesto de ${total ?? ""}`} color={colors.lime} /><Stat main={kills ?? ""} label="eliminaciones" color={colors.coral} /><Stat main={`${Math.floor(Number(seconds) / 86400)} D`} label="vivo hasta el final" color={colors.lime} /><Stat main={missions ?? ""} label="misiones jugadas" color={colors.white} /></View><Image source={story.ghost} style={styles.statsGhost} /></>; }
function Final({ navigation, wrapped, count }: { navigation: Props["navigation"]; wrapped: Wrapped; count: number }) { const card = useRef<View>(null); const share = async () => { try { if (!card.current || !(await Sharing.isAvailableAsync())) throw new Error(); const uri = await captureRef(card, { format: "png", quality: 1 }); await Sharing.shareAsync(uri, { mimeType: "image/png" }); } catch { Alert.alert("No se ha podido compartir", "Prueba de nuevo desde un dispositivo con un menú de compartir disponible."); } }; return <Screen padded={false}><View style={styles.final}><View style={styles.finalProgress}>{Array.from({ length: count }).map((_, i) => <View key={i} style={styles.finalSegment} />)}</View><View ref={card} collapsable={false} style={styles.shareCard}><Text style={styles.wrappedTitle}>GHOSTMARK WRAPPED</Text><Text style={styles.shareGame}>{wrapped.nombre}</Text><Image source={ghost.winner} style={styles.shareGhost} />{wrapped.podio.slice(0, 3).map((entry) => <View key={`${entry.puesto}-${entry.alias}`} style={[styles.podium, entry.puesto === 1 && styles.podiumWinner]}><Text style={styles.place}>{entry.puesto}</Text><Text style={styles.podiumAlias}>{alias(entry.alias)}</Text><Text style={styles.kills}>{entry.eliminaciones}</Text></View>)}<Text style={styles.killsLegend}>eliminaciones</Text></View><View style={styles.actions}><Pressable accessibilityHint="Genera una imagen con datos permitidos y abre el menú del móvil" accessibilityLabel="Compartir imagen" accessibilityRole="button" onPress={() => void share()} style={styles.shareButton}><Ionicons color={colors.ink} name="share-social-outline" size={23} /><Text style={styles.shareText}>COMPARTIR IMAGEN</Text></Pressable><Pressable accessibilityLabel="Volver a mis partidas" accessibilityRole="button" onPress={() => navigation.reset({ index: 0, routes: [{ name: "Home" }] })}><Text style={styles.back}>Volver a mis partidas</Text></Pressable></View></View></Screen>; }

const styles = StyleSheet.create({
  center: { alignItems: "center", flex: 1, gap: 20, justifyContent: "center", padding: 28 }, loading: { color: colors.text, ...bangers(24), textAlign: "center" }, error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 15, lineHeight: 22, textAlign: "center" },
  story: { flex: 1, paddingHorizontal: 24, paddingTop: 42 }, progress: { flexDirection: "row", gap: 6 }, segment: { backgroundColor: "rgba(33,12,48,.28)", borderRadius: 4, flex: 1, height: 5 }, darkOn: { backgroundColor: colors.ink }, lightOff: { backgroundColor: "rgba(255,255,255,.42)" }, lightOn: { backgroundColor: colors.white }, wrappedTitle: { color: colors.ink, ...bangers(20), marginTop: 11 }, lightText: { color: colors.white }, copy: { marginTop: 48 }, winnerCopy: { alignItems: "center", marginTop: 310 }, centered: { textAlign: "center" }, heading: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 20 }, main: { color: colors.ink, ...bangers(78), lineHeight: 82, marginTop: 12 }, sub: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 18, lineHeight: 27, marginTop: 18 }, storyGhost: { bottom: 35, height: 245, position: "absolute", resizeMode: "contain", right: 18, width: 245 }, winnerGhost: { bottom: undefined, height: 260, left: 50, right: 50, top: 88, width: undefined }, quickGhost: { bottom: 22, right: -5 }, missionCard: { backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 20, borderWidth: 3, marginTop: 18, padding: 20, transform: [{ rotate: "-3deg" }] }, missionTag: { alignSelf: "flex-start", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 8, borderWidth: 2, color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 12, paddingHorizontal: 12, paddingVertical: 4 }, missionText: { color: colors.ink, ...bangers(29), lineHeight: 35, marginTop: 17 }, tap: { bottom: 28, color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 13, left: 0, position: "absolute", right: 0, textAlign: "center" }, statsTitle: { color: colors.white, ...bangers(30), marginTop: 36, textAlign: "center" }, stats: { flexDirection: "row", flexWrap: "wrap", gap: 12, marginTop: 22 }, stat: { borderColor: colors.ink, borderRadius: 17, borderWidth: 3, minHeight: 112, padding: 14, width: "47%" }, statMain: { color: colors.ink, ...bangers(52), lineHeight: 58 }, statLabel: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 13 }, statsGhost: { alignSelf: "center", height: 150, marginTop: 58, resizeMode: "contain", width: 160 },
  final: { alignItems: "center", backgroundColor: colors.background, flex: 1, paddingBottom: 26, paddingHorizontal: 28, paddingTop: 44 }, finalProgress: { flexDirection: "row", gap: 6, width: "100%" }, finalSegment: { backgroundColor: colors.white, borderRadius: 4, flex: 1, height: 5 }, shareCard: { backgroundColor: "#ECF9C7", borderColor: colors.ink, borderRadius: 22, borderWidth: 3, marginTop: 36, padding: 19, transform: [{ rotate: "-2deg" }], width: "100%" }, shareGame: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 12 }, shareGhost: { alignSelf: "center", height: 122, resizeMode: "contain", width: 142 }, podium: { alignItems: "center", backgroundColor: "#F3F0D5", borderColor: colors.ink, borderRadius: 12, borderWidth: 2, flexDirection: "row", marginTop: 9, minHeight: 45, paddingHorizontal: 12 }, podiumWinner: { backgroundColor: "#E7D9FF" }, place: { color: colors.ink, ...bangers(25), lineHeight: 34, width: 36 }, podiumAlias: { color: colors.ink, flex: 1, fontFamily: "ZenMaruBold", fontSize: 16 }, kills: { color: colors.ink, ...bangers(23), lineHeight: 31, minWidth: 24, textAlign: "center" }, killsLegend: { alignSelf: "flex-end", color: colors.ink, fontFamily: "ZenMaru", fontSize: 10, marginTop: 2 }, actions: { alignItems: "center", marginTop: "auto", width: "100%" }, shareButton: { alignItems: "center", backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 13, borderWidth: 3, flexDirection: "row", gap: 10, justifyContent: "center", minHeight: 64, paddingHorizontal: 14, width: "100%" }, shareText: { color: colors.ink, ...bangers(18), lineHeight: 28, minHeight: 31, paddingTop: 2, textAlign: "center" }, back: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 14, marginTop: 20, textDecorationLine: "underline" },
});

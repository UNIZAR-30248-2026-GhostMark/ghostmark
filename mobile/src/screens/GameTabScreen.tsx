import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useEffect, useState } from "react";
import { ActivityIndicator, Image, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";

import { ApiError } from "../api/client";
import { getCurrentAccount } from "../api/auth";
import { abandonGame, closeGame, expelPlayer, getDisputes, getMyGames, getSafeZones } from "../api/game";
import { MapZones } from "../components/MapZones";
import { getPlayers } from "../api/inscription";
import { ConfirmDialog } from "../components/ConfirmDialog";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { GameSummary, SafeZone } from "../types/game";
import type { Player } from "../types/inscription";
import type { RootStackParamList } from "../types/navigation";

type Props = NativeStackScreenProps<RootStackParamList, "GameTab">;

export function GameTabScreen({ navigation, route }: Props) {
  const [game, setGame] = useState<GameSummary>();
  const [players, setPlayers] = useState<Player[]>();
  const [error, setError] = useState<string>();
  const [attempt, setAttempt] = useState(0);
  const [isClosing, setIsClosing] = useState(false);
  const [hasDisputes, setHasDisputes] = useState(false);
  const [zones, setZones] = useState<SafeZone[]>();
  const [isLeaving, setIsLeaving] = useState(false);
  const [isExpelling, setIsExpelling] = useState(false);

  useEffect(() => {
    let active = true;
    void Promise.all([
      getMyGames(),
      getPlayers(route.params.gameId),
      // Zonas y disputas son complementos: si uno falla, la partida y sus jugadores siguen visibles.
      getSafeZones(route.params.gameId).catch(() => undefined),
      getDisputes(route.params.gameId).catch(() => undefined),
    ]).then(([games, members, safeZones, disputes]) => {
      const current = games.find((item) => item.id === route.params.gameId);
      if (!current) throw new Error("Partida no disponible");
      if (!active) return;
      if (current.estado === "CERRADA") {
        navigation.replace("GameEnded", { game: current });
        return;
      }
      setGame(current);
      setPlayers(members);
      setZones(safeZones?.zonas ?? []);
      setHasDisputes((disputes?.length ?? 0) > 0);
      setError(undefined);
    }).catch((requestError: unknown) => {
      if (active) setError(requestError instanceof ApiError ? requestError.message : "No hemos podido cargar la partida. Comprueba la conexión e inténtalo de nuevo.");
    });
    return () => { active = false; };
  }, [attempt, navigation, route.params.gameId]);

  const [confirmingClose, setConfirmingClose] = useState(false);
  const [confirmingAbandon, setConfirmingAbandon] = useState(false);
  const [playerToExpel, setPlayerToExpel] = useState<Player>();

  function confirmFinish() {
    // Cerrar no se puede deshacer y termina la partida para todos (R11-24).
    setConfirmingClose(true);
  }

  async function finishGame() {
    setError(undefined);
    setIsClosing(true);
    try {
      const closed = await closeGame(route.params.gameId);
      navigation.replace("GameEnded", { game: closed });
    } catch (requestError) {
      setError(requestError instanceof ApiError ? requestError.message : "No hemos podido cerrar la partida. Inténtalo de nuevo.");
    } finally {
      setIsClosing(false);
    }
  }

  async function leaveGame() {
    if (isLeaving) return;
    setError(undefined);
    setIsLeaving(true);
    try {
      await abandonGame(route.params.gameId);
      navigation.reset({ index: 0, routes: [{ name: "Home" }] });
    } catch (requestError) {
      setError(leaveErrorMessage(requestError, "No hemos podido abandonar la partida. Inténtalo de nuevo.", true));
    } finally {
      setIsLeaving(false);
      setConfirmingAbandon(false);
    }
  }

  async function expelSelectedPlayer() {
    if (!playerToExpel || isExpelling) return;
    setError(undefined);
    setIsExpelling(true);
    try {
      await expelPlayer(route.params.gameId, playerToExpel.id);
      setAttempt((value) => value + 1);
    } catch (requestError) {
      setError(leaveErrorMessage(requestError, "No hemos podido expulsar al jugador. Inténtalo de nuevo.", false));
    } finally {
      setIsExpelling(false);
      setPlayerToExpel(undefined);
    }
  }

  const currentAlias = getCurrentAccount()?.alias;
  const dialog = playerToExpel
    ? { confirmDisabled: isExpelling, confirmLabel: isExpelling ? "EXPULSANDO…" : "Expulsar", destructive: true, message: "No se puede deshacer. Su cazador heredará su objetivo y su misión.", onCancel: () => setPlayerToExpel(undefined), onConfirm: () => { void expelSelectedPlayer(); }, title: `¿Expulsar a ${playerToExpel.alias ?? "este jugador"}?`, visible: true }
    : confirmingAbandon
      ? { confirmDisabled: isLeaving, confirmLabel: isLeaving ? "ABANDONANDO…" : "Abandonar", destructive: true, message: "Saldrás de esta partida y tu cazador heredará tu objetivo. No cuenta como una eliminación.", onCancel: () => setConfirmingAbandon(false), onConfirm: () => { void leaveGame(); }, title: "¿Abandonar la partida?", visible: true }
      : { confirmLabel: "Cerrar", destructive: true, message: "Termina para todos y no se puede deshacer.", onCancel: () => setConfirmingClose(false), onConfirm: () => { setConfirmingClose(false); void finishGame(); }, title: "¿Cerrar la partida?", visible: confirmingClose };

  return <Screen padded={false}><View style={styles.screen}>
    <ScrollView contentContainerStyle={styles.content} showsVerticalScrollIndicator={false}>
      <Tabs game={game} navigation={navigation} />
      {error ? <View style={styles.errorState}><Text accessibilityLiveRegion="polite" style={styles.error}>{error}</Text><PrimaryButton onPress={() => setAttempt((value) => value + 1)}>REINTENTAR</PrimaryButton></View>
        : !game || !players ? <View style={styles.loading}><ActivityIndicator color={colors.lime} size="large" /><Text style={styles.loadingText}>CARGANDO PARTIDA…</Text></View>
          : <>{game.soyMaster ? <MasterTasks disputes={game.disputasPorArbitrar ?? 0} reports={game.reportesSinVer ?? 0} /> : null}<ZonesPanel navigation={navigation} zones={zones ?? []} /><View style={styles.playersHeading}><Text style={styles.sectionTitle}>JUGADORES</Text>{players.every((player) => player.estado) ? <Text style={styles.count}>{players.filter((player) => player.estado === "VIVO").length} vivos de {players.length}</Text> : null}</View><View style={styles.players}>{orderPlayers(players).map((player) => <PlayerRow canExpel={game.soyMaster && !player.esMaster && (player.estado === "VIVO" || player.estado === "ELIMINADO")} currentAlias={currentAlias} disabled={isExpelling} key={player.id} onExpel={() => setPlayerToExpel(player)} player={player} />)}</View></>}
    </ScrollView>
    {game ? <Actions canAbandon={game.soyJugador} canReport={game.soyJugador} gameId={game.id} hasDisputes={hasDisputes} isClosing={isClosing} isLeaving={isLeaving} isMaster={game.soyMaster} navigation={navigation} onAbandon={() => setConfirmingAbandon(true)} onClose={confirmFinish} onOpenReports={() => { setGame({ ...game, reportesSinVer: 0 }); navigation.navigate("ReportList", { gameId: game.id }); }} /> : null}
    <ConfirmDialog {...dialog} />
  </View></Screen>;
}

function Tabs({ game, navigation }: { game?: GameSummary; navigation: Props["navigation"] }) {
  return <View style={styles.topNavigation}>
    <Pressable accessibilityLabel="Volver a mis partidas" accessibilityRole="button" onPress={() => navigation.reset({ index: 0, routes: [{ name: "Home" }] })} style={styles.homeButton}><Text style={styles.homeButtonText}>←</Text></Pressable>
    <View style={styles.tabs}>
      {/* El máster que no juega no tiene misión: su barra es Feed y Partida (R11-36). */}
      {game?.soyJugador ? <Pressable accessibilityLabel="Ir a mi misión" accessibilityRole="button" onPress={() => navigation.navigate("MissionCard", { gameId: game.id })} style={styles.tab}><Text style={styles.tabText}>Misión</Text></Pressable> : !game ? <View style={styles.tab}><Text style={styles.tabText}>Misión</Text></View> : null}
      {game ? <Pressable accessibilityLabel="Ir al feed" accessibilityRole="button" onPress={() => navigation.navigate("Feed", { gameId: game.id, isPlayer: game.soyJugador })} style={styles.tab}><Text style={styles.tabText}>Feed</Text></Pressable> : <View style={styles.tab}><Text style={styles.tabText}>Feed</Text></View>}
      <View style={styles.tabOn}><Text style={styles.tabOnText}>PARTIDA</Text></View>
    </View>
  </View>;
}

function MasterTasks({ disputes, reports }: { disputes: number; reports: number }) {
  // Las tarjetas solo resumen el trabajo pendiente. Las dos acciones viven juntas en el pie,
  // evitando que «Reportes» tenga un flujo distinto al de «Disputas».
  return <View><Text style={styles.sectionTitle}>TAREAS DE MÁSTER</Text><View style={styles.taskRow}><TaskCard color="white" label="Disputas" number={disputes} /><TaskCard color="purple" label="Reportes" number={reports} /></View></View>;
}

function TaskCard({ color, label, number = 0 }: { color: "white" | "lavender" | "purple"; label: string; number?: number }) {
  const colorStyle = color === "white" ? styles.taskWhite : color === "lavender" ? styles.taskLavender : styles.taskPurple;
  const textStyle = color === "purple" ? styles.taskTextLight : undefined;
  return <View style={[styles.taskCard, colorStyle]}><Text style={[styles.taskNumber, textStyle]}>{number}</Text><Text style={[styles.taskLabel, textStyle]}>{label}</Text></View>;
}

function ZonesPanel({ navigation, zones }: { navigation: Props["navigation"]; zones: SafeZone[] }) {
  if (!zones.length) return null;
  return <View><View style={styles.zonesHeading}><Text style={styles.sectionTitle}>ZONAS SEGURAS</Text><Text style={styles.zoneCount}>{zones.length} {zones.length === 1 ? "zona" : "zonas"}</Text></View><View style={styles.mapPreview}><MapZones height={194} interactive={false} zones={zones} /><Pressable accessibilityHint="Abre el mapa a pantalla completa" accessibilityLabel="Ver mapa de zonas seguras" accessibilityRole="button" onPress={() => navigation.navigate("SafeZonesMap", { zones })} style={styles.mapTapTarget}><View pointerEvents="none" style={styles.mapPreviewHint}><Text style={styles.mapPreviewText}>VER MAPA</Text></View></Pressable></View><View style={styles.zoneNote}><Text style={styles.zoneShield}>⌾</Text><Text style={styles.zoneNoteText}>No se elimina dentro de una zona. Nadie ve dónde estás.</Text></View></View>;
}

/** El último vivo no puede irse: la partida se cierra sola al vencer el plazo de disputa (R12-77). */
export function leaveErrorMessage(requestError: unknown, fallback: string, self: boolean) {
  if (!(requestError instanceof ApiError)) return fallback;
  if (requestError.code === "ULTIMO_VIVO") return self ? "Eres el único vivo: la partida se cierra sola en unos minutos." : "Es el único vivo: la partida se cierra sola en unos minutos.";
  if (requestError.code === "JUGADOR_FUERA") return self ? "Ya no estás en esta partida." : "Ese jugador ya no está en la partida.";
  if (requestError.code === "PARTIDA_NO_EN_JUEGO") return "La partida ya no está en juego.";
  return requestError.message;
}

export function orderPlayers(players: Player[]) {
  return [...players].sort((left, right) => Number(left.estado !== "VIVO") - Number(right.estado !== "VIVO"));
}

function PlayerRow({ canExpel, currentAlias, disabled, onExpel, player }: { canExpel: boolean; currentAlias?: string; disabled: boolean; onExpel: () => void; player: Player }) {
  // Sin estado (el servidor aún no lo manda) no se pinta: no se sabe si está vivo.
  const state = player.estado;
  const inactive = state !== "VIVO";
  const isCurrentPlayer = player.alias !== null && player.alias === currentAlias;
  const stateLabel = state === "ABANDONADO" ? "ABANDONÓ" : state;
  return <View style={[styles.playerRow, inactive && styles.playerInactive]}><Image source={require("../../assets/ghosts/fantasma-saluda.png")} style={[styles.playerGhost, inactive && styles.playerGhostInactive]} /><Text numberOfLines={1} style={[styles.playerName, canExpel && styles.playerNameWithExpel]}>{player.alias ?? "Cuenta eliminada"}{isCurrentPlayer ? " (tú)" : ""}{player.esMaster ? " (máster)" : ""}</Text>{canExpel ? <Pressable accessibilityLabel={`Expulsar a ${player.alias ?? "jugador"}`} accessibilityRole="button" disabled={disabled} onPress={onExpel} style={({ pressed }) => [styles.expelButton, disabled && styles.disabled, pressed && styles.pressed]}><Text adjustsFontSizeToFit minimumFontScale={0.72} numberOfLines={1} style={styles.expelText}>EXPULSAR</Text></Pressable> : null}{state ? <Text style={[styles.playerState, state === "VIVO" ? styles.playerAlive : state === "ELIMINADO" ? styles.playerEliminated : styles.playerInactiveState]}>{stateLabel}</Text> : null}</View>;
}

function Actions({ canAbandon, canReport, gameId, hasDisputes, isClosing, isLeaving, isMaster, navigation, onAbandon, onClose, onOpenReports }: { canAbandon: boolean; canReport: boolean; gameId: string; hasDisputes: boolean; isClosing: boolean; isLeaving: boolean; isMaster: boolean; navigation: Props["navigation"]; onAbandon: () => void; onClose: () => void; onOpenReports: () => void }) {
  const canSeeDisputes = isMaster || hasDisputes;
  return <View style={styles.footer}>{canSeeDisputes || isMaster ? <View style={styles.taskActions}>{canSeeDisputes ? <Pressable accessibilityLabel="Ver disputas" accessibilityRole="button" onPress={() => navigation.navigate("DisputeList", { gameId })} style={({ pressed }) => [styles.disputesButton, isMaster && styles.taskAction, pressed && styles.pressed]}><Text style={styles.disputesText}>VER DISPUTAS</Text></Pressable> : null}{isMaster ? <Pressable accessibilityLabel="Ver reportes" accessibilityRole="button" onPress={onOpenReports} style={({ pressed }) => [styles.reportsButton, styles.taskAction, pressed && styles.pressed]}><Text style={styles.reportsText}>VER REPORTES</Text></Pressable> : null}</View> : null}<View style={styles.actionRow}>{canReport ? <Pressable accessibilityLabel="Reportar" accessibilityRole="button" onPress={() => navigation.navigate("Report", { gameId })} style={({ pressed }) => [styles.reportButton, pressed && styles.pressed]}><Text style={styles.reportText}>REPORTAR</Text></Pressable> : null}<Pressable accessibilityLabel="Abandonar" accessibilityRole="button" disabled={!canAbandon || isLeaving} onPress={onAbandon} style={({ pressed }) => [styles.abandonButton, (!canAbandon || isLeaving) && styles.disabled, pressed && styles.pressed]}><Text style={styles.abandonText}>{isLeaving ? "ABANDONANDO…" : "ABANDONAR"}</Text></Pressable>{isMaster ? <Pressable accessibilityLabel="Cerrar partida" accessibilityRole="button" disabled={isClosing} onPress={onClose} style={({ pressed }) => [styles.closeButton, (pressed || isClosing) && styles.pressed]}><Text adjustsFontSizeToFit minimumFontScale={0.7} numberOfLines={1} style={styles.closeText}>{isClosing ? "CERRANDO…" : "CERRAR PARTIDA"}</Text></Pressable> : null}</View></View>;
}

const styles = StyleSheet.create({
  screen: { backgroundColor: colors.background, flex: 1 }, content: { flexGrow: 1, paddingHorizontal: 24, paddingTop: 18 },
  topNavigation: { alignItems: "center", flexDirection: "row", gap: 8 }, homeButton: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 2, height: 45, justifyContent: "center", width: 45 }, homeButtonText: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 27, lineHeight: 32, marginTop: -2 }, tabs: { backgroundColor: colors.ink, borderRadius: 15, flex: 1, flexDirection: "row", height: 49, padding: 4 }, tab: { alignItems: "center", flex: 1, justifyContent: "center" }, tabOn: { alignItems: "center", backgroundColor: colors.white, borderColor: "#CFC2DD", borderRadius: 11, borderWidth: 2, flex: 1, justifyContent: "center" }, tabText: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 13 }, tabOnText: { color: colors.ink, ...bangers(18) },
  sectionTitle: { color: colors.text, ...bangers(28), marginTop: 22 }, taskRow: { flexDirection: "row", gap: 9, marginTop: 9 }, taskCard: { borderColor: colors.ink, borderRadius: 12, borderWidth: 3, flex: 1, minHeight: 70, paddingHorizontal: 10, paddingVertical: 7 }, taskWhite: { backgroundColor: colors.white }, taskLavender: { backgroundColor: "#D7C6FF" }, taskPurple: { backgroundColor: colors.surfaceRaised, borderColor: colors.border }, taskNumber: { color: colors.ink, ...bangers(29), lineHeight: 37 }, taskLabel: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11, marginTop: 1 }, taskTextLight: { color: colors.white },
  playersHeading: { alignItems: "center", flexDirection: "row", justifyContent: "space-between" }, count: { backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 8, borderWidth: 2, color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11, marginTop: 22, paddingHorizontal: 9, paddingVertical: 4 }, players: { gap: 7, marginTop: 10, paddingBottom: 22 }, playerRow: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 11, borderWidth: 3, flexDirection: "row", minHeight: 54, paddingHorizontal: 8 }, playerInactive: { backgroundColor: "#38284B", borderColor: "#635173" }, playerGhost: { height: 39, resizeMode: "contain", width: 42 }, playerGhostInactive: { opacity: 0.38, tintColor: "#D4CBDC" }, playerName: { color: colors.text, flex: 1, fontFamily: "ZenMaruBold", fontSize: 14, marginLeft: 5 }, playerNameWithExpel: { fontSize: 12 }, playerState: { borderColor: colors.ink, borderRadius: 7, borderWidth: 1, color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 9, paddingHorizontal: 7, paddingVertical: 4 }, playerAlive: { backgroundColor: colors.lime }, playerEliminated: { backgroundColor: colors.danger }, playerInactiveState: { backgroundColor: "#9C91AC", color: colors.ink }, expelButton: { alignItems: "center", backgroundColor: colors.danger, borderColor: colors.ink, borderRadius: 7, borderWidth: 2, justifyContent: "center", marginRight: 5, minHeight: 31, paddingHorizontal: 5, width: 68 }, expelText: { alignSelf: "stretch", color: colors.ink, ...bangers(11), lineHeight: 15, textAlign: "center" },
  zonesHeading: { alignItems: "center", flexDirection: "row", justifyContent: "space-between" }, zoneCount: { backgroundColor: "#D7C6FF", borderColor: colors.ink, borderRadius: 8, borderWidth: 2, color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 10, marginTop: 22, paddingHorizontal: 9, paddingVertical: 4 }, mapPreview: { borderRadius: 19, marginTop: 7, overflow: "hidden", position: "relative" }, mapTapTarget: { bottom: 0, left: 0, position: "absolute", right: 0, top: 0, zIndex: 3 }, mapPreviewHint: { alignItems: "center", backgroundColor: "rgba(18,6,31,.77)", borderColor: colors.lime, borderRadius: 9, borderWidth: 2, bottom: 11, left: 11, paddingHorizontal: 11, paddingVertical: 5, position: "absolute", right: 11 }, mapPreviewText: { color: colors.lime, ...bangers(16), lineHeight: 19, textAlign: "center" }, zoneNote: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 11, borderWidth: 3, flexDirection: "row", gap: 8, marginTop: 13, minHeight: 58, paddingHorizontal: 12 }, zoneShield: { color: colors.lime, fontSize: 23 }, zoneNoteText: { color: colors.text, flex: 1, fontFamily: "ZenMaruBold", fontSize: 11, lineHeight: 16 },
  footer: { gap: 9, paddingBottom: 12, paddingHorizontal: 24, paddingTop: 8 }, taskActions: { flexDirection: "row", gap: 8 }, taskAction: { flex: 1 }, disputesButton: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 12, borderWidth: 3, boxShadow: `0px 5px 0px ${colors.border}`, justifyContent: "center", minHeight: 51 }, reportsButton: { alignItems: "center", backgroundColor: "#D7C6FF", borderColor: colors.ink, borderRadius: 12, borderWidth: 3, boxShadow: `0px 5px 0px ${colors.border}`, justifyContent: "center", minHeight: 51 }, disputesText: { alignSelf: "stretch", color: colors.ink, ...bangers(18), lineHeight: 26, paddingTop: 4, textAlign: "center" }, reportsText: { alignSelf: "stretch", color: colors.ink, ...bangers(18), lineHeight: 26, paddingTop: 4, textAlign: "center" }, actionRow: { flexDirection: "row", gap: 7 }, reportButton: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 3, flex: 1, justifyContent: "center", minHeight: 50, paddingHorizontal: 5 }, abandonButton: { alignItems: "center", backgroundColor: colors.danger, borderColor: colors.ink, borderRadius: 12, borderWidth: 3, flex: 1.1, justifyContent: "center", minHeight: 50, paddingHorizontal: 5 }, closeButton: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 12, borderWidth: 3, flex: 1.45, justifyContent: "center", minHeight: 50, paddingHorizontal: 6 }, reportText: { color: colors.white, ...bangers(15), textAlign: "center" }, abandonText: { color: colors.ink, ...bangers(15), textAlign: "center" }, closeText: { alignSelf: "stretch", color: colors.ink, ...bangers(15), textAlign: "center" }, disabled: { opacity: 0.5 }, loading: { alignItems: "center", gap: 13, marginTop: 80 }, loadingText: { color: colors.text, ...bangers(24) }, errorState: { alignItems: "center", gap: 16, marginTop: 70 }, error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 14, lineHeight: 20, textAlign: "center" }, pressed: { opacity: 0.78, transform: [{ scale: 0.97 }] },
});

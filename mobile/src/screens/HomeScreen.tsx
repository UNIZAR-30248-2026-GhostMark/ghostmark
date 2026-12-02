import { Ionicons } from "@expo/vector-icons";
import { useIsFocused } from "@react-navigation/native";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useEffect, useState } from "react";
import { ActivityIndicator, Image, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";
import Svg, { Line } from "react-native-svg";

import { getMyGames } from "../api/game";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { colors } from "../theme/colors";
import { bangers } from "../theme/bangers";
import type { GameSummary } from "../types/game";
import type { RootStackParamList } from "../types/navigation";
import { formatGameDate } from "../utils/gameDate";
import { resultSentence } from "../utils/gameResult";
import { serverWakeupMessage, useServerWakeupNotice } from "../utils/serverWakeup";

type Props = NativeStackScreenProps<RootStackParamList, "Home">;
const stateLabels: Record<GameSummary["estado"], string> = {
  EN_INSCRIPCION: "Inscripción abierta",
  EN_JUEGO: "En juego",
  CANCELADA: "Cancelada",
  CERRADA: "Cerrada",
};

export function selectHomeGames(games: GameSummary[]) {
  // En grande, la activa: en juego y, si no hay, en inscripción. Una cerrada solo si no hay
  // ninguna activa (R11-23); una cancelada nunca (R10-37). Dentro de cada grupo manda el orden
  // del servidor: primero la partida a la que el jugador se unió o que creó más tarde (R12-50).
  const orderedGames = games
    .map((game, index) => ({ game, index }))
    .sort((left, right) => gameOrder(left.game) - gameOrder(right.game)
      || left.index - right.index);
  // Una partida en juego que el jugador abandonó o de la que lo expulsaron va con las terminadas (R12-70).
  const featuredGame = orderedGames.find(({ game }) => game.estado === "EN_JUEGO" && !isOutOfGame(game))?.game
    ?? orderedGames.find(({ game }) => game.estado === "EN_INSCRIPCION")?.game
    ?? orderedGames.find(({ game }) => game.estado === "CERRADA" || isOutOfGame(game))?.game;
  return {
    featuredGame,
    // Las partidas que siguen vivas no deben quedar mezcladas debajo del historial cerrado.
    otherGames: orderedGames
      .filter(({ game }) => game.id !== featuredGame?.id)
      .map(({ game }) => game),
  };
}

function gameOrder(game: GameSummary) {
  if (game.estado === "CERRADA" || isOutOfGame(game)) return 2;
  if (game.estado === "EN_JUEGO") return 0;
  if (game.estado === "EN_INSCRIPCION") return 1;
  return 3;
}

/**
 * Ya no juega en una partida que sigue en juego. Al cerrarse ve el resultado como todos, y el máster
 * que juega y abandona sigue siendo máster, así que entra en la pestaña Partida (R12-70, R12-88).
 */
export function isOutOfGame(game: GameSummary) {
  return game.estado === "EN_JUEGO" && !game.soyMaster && (game.miEstado === "ABANDONADO" || game.miEstado === "EXPULSADO");
}

function gameStatus(game: GameSummary) {
  if (isOutOfGame(game)) return game.miEstado === "EXPULSADO" ? "Te han expulsado" : "Has abandonado";
  return stateLabels[game.estado];
}

export function HomeScreen({ navigation, route }: Props) {
  const [games, setGames] = useState<GameSummary[]>(route.params?.createdGame ? [route.params.createdGame] : []);
  const [gamesState, setGamesState] = useState<"loading" | "error" | "loaded">(route.params?.createdGame ? "loaded" : "loading");
  const [attempt, setAttempt] = useState(0);
  const { featuredGame, otherGames } = selectHomeGames(games);
  const showServerWakeupNotice = useServerWakeupNotice(gamesState === "loading", attempt);
  const isFocused = useIsFocused();

  // Se recarga cada vez que se vuelve a Inicio, por ejemplo tras inscribirse por QR (R11-39).
  useEffect(() => {
    if (!isFocused) return undefined;
    let mounted = true;
    void getMyGames().then((saved) => {
      if (mounted) {
        setGames(saved);
        setGamesState("loaded");
      }
    }).catch(() => {
      if (mounted && !route.params?.createdGame) setGamesState("error");
    });
    return () => { mounted = false; };
  }, [attempt, isFocused, route.params?.createdGame]);

  function retryGames() {
    setGamesState("loading");
    setAttempt((value) => value + 1);
  }

  const hasGames = Boolean(featuredGame) || otherGames.length > 0;

  return <Screen padded={false}><View style={styles.screen}><View style={styles.content}><ScrollView contentContainerStyle={styles.gamesContent} showsVerticalScrollIndicator={false}><Header />{gamesState === "loading" ? <LoadingGames showServerWakeupNotice={showServerWakeupNotice} /> : gamesState === "error" ? <GamesLoadError onRetry={retryGames} /> : hasGames ? <>{featuredGame ? <FeaturedGame game={featuredGame} navigation={navigation} /> : null}<Text style={styles.otherTitle}>{featuredGame ? "TUS OTRAS PARTIDAS" : "TUS PARTIDAS"}</Text>{otherGames.map((game) => <OtherGame game={game} key={game.id} navigation={navigation} />)}{featuredGame && otherGames.length === 0 ? <Text style={styles.otherEmpty}>Todavía no tienes otras partidas.</Text> : null}</> : <EmptyGames />}</ScrollView><View style={styles.actions}><Pressable accessibilityRole="button" onPress={() => navigation.navigate("CreateGameData")} style={({ pressed }) => [styles.createButton, pressed && styles.pressed]}><Text style={[styles.createText, bangersLayout.buttonText]}>CREAR PARTIDA</Text></Pressable><Pressable accessibilityRole="button" onPress={() => navigation.navigate("ScanInvitation")} style={({ pressed }) => [styles.joinButton, pressed && styles.pressed]}><Text style={[styles.joinText, bangersLayout.buttonText]}>UNIRSE</Text></Pressable></View></View><BottomBar navigation={navigation} /></View></Screen>;
}

function Header() { return <View style={styles.header}><View style={[styles.brand, bangersLayout.brand]}><Image accessibilityLabel="GhostMark" source={require("../../assets/ghosts/fantasma-saluda.png")} style={styles.brandGhost} /><Text style={[styles.brandText, bangersLayout.brandText]}>GHOSTMARK</Text></View><View style={styles.notification}><Ionicons color={colors.text} name="notifications-outline" size={22} /></View></View>; }
/** Abre una partida en la pantalla que le toca según su estado y el del jugador: desde Inicio y desde un aviso (13a.3). */
export function openGame(navigation: Pick<Props["navigation"], "navigate">, game: GameSummary) {
  if (isOutOfGame(game)) navigation.navigate("OutOfGame", { game });
  else if (game.estado === "CERRADA") navigation.navigate("GameEnded", { game });
  else if (game.estado === "EN_JUEGO" && game.soyMaster) navigation.navigate("GameTab", { gameId: game.id });
  else if (game.estado === "EN_JUEGO" && game.soyJugador) navigation.navigate("MissionCard", { gameId: game.id });
  else if (game.estado === "EN_JUEGO") navigation.navigate("GameStarted", { game });
  else if (game.estado === "CANCELADA") navigation.navigate("GameCancelled", { game });
  else navigation.navigate("WaitingRoom", { gameId: game.id, game });
}
// Todos parten del mismo punto, oculto por el fantasma, para formar un abanico y no trazos sueltos.
const featuredRayEnds = [
  [8, 10], [75, 0], [145, 0], [215, 0], [285, 0], [350, 17],
  [360, 65], [360, 123], [360, 185], [330, 245], [270, 307],
  [210, 307], [145, 307], [75, 307], [9, 270], [0, 210], [0, 155], [0, 100], [0, 47],
] as const;

function FeaturedRays() {
  return <Svg pointerEvents="none" preserveAspectRatio="none" style={styles.featuredRays} viewBox="0 0 360 307">{featuredRayEnds.map(([x2, y2], index) => <Line key={index} stroke="rgba(255,255,255,0.42)" strokeWidth={3} x1={278} x2={x2} y1={118} y2={y2} />)}</Svg>;
}

function DisputeBadge({ game, compact = false }: { game: GameSummary; compact?: boolean }) {
  const pending = game.disputasPorArbitrar ?? 0;
  if (pending <= 0 && !game.disputaAbierta) return null;
  const arbitration = pending > 0;
  const label = arbitration ? (pending === 1 ? "DISPUTA POR ARBITRAR" : `${pending} DISPUTAS POR ARBITRAR`) : "DISPUTA ABIERTA";
  return <View accessibilityLabel={arbitration ? (pending === 1 ? "1 disputa por arbitrar" : `${pending} disputas por arbitrar`) : "Disputa abierta"} style={[styles.disputeBadge, compact && styles.disputeBadgeCompact, arbitration ? styles.arbitrationBadge : styles.openDisputeBadge]}><Ionicons color={colors.ink} name="scale-outline" size={compact ? 12 : 14} /><Text numberOfLines={1} style={[styles.disputeBadgeText, compact && styles.disputeBadgeTextCompact, arbitration && styles.arbitrationBadgeText]}>{label}</Text></View>;
}
function FeaturedGame({ game, navigation }: { game: GameSummary; navigation: Props["navigation"] }) { const closedAt = game.resultado?.cerradaEn ?? game.finEn; const out = isOutOfGame(game); const marked = Boolean(game.disputaAbierta || (game.disputasPorArbitrar ?? 0) > 0); return <Pressable accessibilityRole="button" onPress={() => openGame(navigation, game)} style={({ pressed }) => [styles.featured, out && styles.gameOut, pressed && styles.pressed]}><FeaturedRays /><View style={styles.state}><Text style={styles.stateText}>{gameStatus(game)}</Text></View><DisputeBadge game={game} /><Image accessibilityLabel="Fantasma de la partida" source={require("../../assets/ghosts/fantasma-picaro.png")} style={styles.featuredGhost} /><Text style={[styles.featuredTitle, marked && styles.featuredTitleMarked]}>{game.nombre.toUpperCase()}</Text><Text style={styles.ends}>{out ? "Ya no participas en esta partida" : game.estado === "CERRADA" ? `Cerrada el ${formatGameDate(closedAt)}` : `Hasta el ${formatGameDate(game.finEn)}`}</Text>{game.estado === "EN_JUEGO" && game.soyJugador && !out ? <View style={styles.missionButton}><Text style={[styles.missionText, bangersLayout.buttonText]}>VER MISIÓN</Text></View> : null}</Pressable>; }
function OtherGame({ game, navigation }: { game: GameSummary; navigation: Props["navigation"] }) { const out = isOutOfGame(game); return <Pressable accessibilityRole="button" onPress={() => openGame(navigation, game)} style={({ pressed }) => [styles.otherCard, (game.estado === "CERRADA" || out) && styles.closedCard, pressed && styles.pressed]}><View style={styles.otherCopy}><Text style={styles.otherName}>{game.nombre}</Text><View style={styles.otherMeta}><Text style={styles.otherInfo}>{out ? gameStatus(game) : game.estado === "EN_INSCRIPCION" ? `Inscripción · empieza ${formatGameDate(game.inicioEn)}` : game.estado === "CERRADA" ? `Cerrada · ${resultLabel(game)}` : gameStatus(game)}</Text><DisputeBadge compact game={game} /></View></View><Ionicons color={colors.ink} name="chevron-forward" size={24} /></Pressable>; }
function resultLabel(game: GameSummary) { return game.resultado ? resultSentence(game.resultado) : "Resultado disponible"; }
function EmptyGames() { return <View style={styles.emptyCard}><Image accessibilityLabel="Fantasma esperando partidas" source={require("../../assets/ghosts/fantasma-pensativo.png")} style={styles.emptyGhost} /><Text style={styles.emptyTitle}>TODAVÍA NO HAY PARTIDAS</Text><Text style={styles.emptyText}>Cuando crees una partida o te unas a una, aparecerá aquí.</Text></View>; }
function LoadingGames({ showServerWakeupNotice }: { showServerWakeupNotice: boolean }) { return <View style={styles.loadingCard}><ActivityIndicator accessibilityLabel="Cargando partidas" color={colors.lime} size="large" /><Text style={styles.loadingText}>CARGANDO TUS PARTIDAS…</Text>{showServerWakeupNotice ? <Text accessibilityLiveRegion="polite" style={styles.loadingHint}>{serverWakeupMessage}</Text> : null}</View>; }
function GamesLoadError({ onRetry }: { onRetry: () => void }) { return <View style={styles.loadingCard}><Text accessibilityLiveRegion="polite" style={styles.errorText}>No hemos podido cargar tus partidas. Comprueba tu conexión.</Text><PrimaryButton onPress={onRetry}>REINTENTAR</PrimaryButton></View>; }
function BottomBar({ navigation }: Pick<Props, "navigation">) { return <View style={styles.bottomBar}><View style={[styles.navItem, styles.navActive]}><Ionicons color={colors.ink} name="game-controller-outline" size={19} /><Text style={[styles.navText, styles.navTextActive]}>Partidas</Text></View><Pressable accessibilityRole="button" onPress={() => navigation.navigate("Friends")} style={({ pressed }) => [styles.navItem, pressed && styles.pressed]}><Ionicons color={colors.textMuted} name="people-outline" size={19} /><Text style={styles.navText}>Amigos</Text></Pressable><Pressable accessibilityRole="button" onPress={() => navigation.navigate("Profile")} style={({ pressed }) => [styles.navItem, pressed && styles.pressed]}><Ionicons color={colors.textMuted} name="person-circle-outline" size={20} /><Text style={styles.navText}>Perfil</Text></Pressable></View>; }

const styles = StyleSheet.create({
  screen: { backgroundColor: colors.background, flex: 1 }, content: { flex: 1 }, gamesContent: { paddingHorizontal: 24, paddingTop: 16 }, header: { alignItems: "center", flexDirection: "row", justifyContent: "space-between" }, brand: { alignItems: "center", flexDirection: "row", gap: 8 }, brandGhost: { height: 38, resizeMode: "contain", width: 38 }, brandText: { color: colors.text, ...bangers(30), letterSpacing: 1 }, notification: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 2, height: 42, justifyContent: "center", position: "relative", width: 42 }, featured: { backgroundColor: "#7D34BF", borderColor: colors.border, borderRadius: 13, borderWidth: 3, height: 307, marginTop: 25, overflow: "hidden", padding: 16, position: "relative" }, gameOut: { opacity: 0.7 }, state: { alignSelf: "flex-start", backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 8, borderWidth: 2, paddingHorizontal: 11, paddingVertical: 5, transform: [{ rotate: "-5deg" }] }, stateText: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11 }, featuredTitle: { color: colors.white, ...bangers(34), letterSpacing: 0.5, lineHeight: 36, marginTop: 20, maxWidth: "62%", textShadowColor: colors.ink, textShadowOffset: { height: 2, width: 1 }, textShadowRadius: 0 }, featuredTitleMarked: { marginTop: 47 }, featuredRays: { bottom: 0, left: 0, position: "absolute", right: 0, top: 0 }, featuredGhost: { height: 188, position: "absolute", resizeMode: "contain", right: -12, top: 20, width: 195 }, ends: { bottom: 78, color: colors.white, fontFamily: "ZenMaruBold", fontSize: 12, left: 16, position: "absolute" }, missionButton: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 13, borderWidth: 3, bottom: 16, boxShadow: `0px 5px 0px ${colors.ink}`, justifyContent: "center", left: 14, minHeight: 54, position: "absolute", right: 14 }, missionText: { color: colors.ink, ...bangers(22) }, disputeBadge: { alignItems: "center", borderColor: colors.ink, borderRadius: 9, borderWidth: 1.5, flexDirection: "row", gap: 4, left: 16, paddingHorizontal: 7, paddingVertical: 4, position: "absolute", top: 55 }, openDisputeBadge: { backgroundColor: colors.danger }, arbitrationBadge: { backgroundColor: colors.lime }, disputeBadgeText: { color: colors.ink, ...bangers(13), letterSpacing: 0.25 }, arbitrationBadgeText: { color: colors.ink }, disputeBadgeCompact: { alignSelf: "center", left: undefined, marginTop: 0, paddingHorizontal: 6, paddingVertical: 3, position: "relative", top: undefined }, disputeBadgeTextCompact: { ...bangers(11) }, otherTitle: { color: colors.text, ...bangers(27), marginTop: 24 }, otherEmpty: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 13, marginTop: 8 }, otherCard: { alignItems: "center", backgroundColor: "#D8C4FF", borderColor: colors.ink, borderRadius: 11, borderWidth: 2, flexDirection: "row", justifyContent: "space-between", marginTop: 10, paddingHorizontal: 13, paddingVertical: 11 }, closedCard: { backgroundColor: colors.limePale }, otherCopy: { flex: 1, paddingRight: 8 }, otherMeta: { alignItems: "center", flexDirection: "row", gap: 7, marginTop: 3 }, otherName: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 14 }, otherInfo: { color: colors.ink, fontFamily: "ZenMaru", fontSize: 11 }, emptyCard: { alignItems: "center", backgroundColor: colors.surface, borderColor: colors.border, borderRadius: 20, borderWidth: 3, marginTop: 38, paddingHorizontal: 22, paddingVertical: 24 }, emptyGhost: { height: 120, resizeMode: "contain", width: 145 }, emptyTitle: { color: colors.text, ...bangers(23), marginTop: 8, textAlign: "center" }, emptyText: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 14, lineHeight: 20, marginTop: 6, textAlign: "center" }, loadingCard: { alignItems: "center", backgroundColor: colors.surface, borderColor: colors.border, borderRadius: 20, borderWidth: 3, gap: 14, marginTop: 38, paddingHorizontal: 22, paddingVertical: 38 }, loadingText: { color: colors.text, ...bangers(23), textAlign: "center" }, loadingHint: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 13, lineHeight: 19, textAlign: "center" }, errorText: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 14, lineHeight: 20, textAlign: "center" }, actions: { flexDirection: "row", gap: 10, marginHorizontal: 24, marginTop: 10, paddingBottom: 12 }, createButton: { alignItems: "center", backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 13, borderWidth: 2, flex: 1, justifyContent: "center", minHeight: 52 }, createText: { color: colors.ink, ...bangers(18) }, joinButton: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 13, borderWidth: 2, flex: 1, justifyContent: "center", minHeight: 52 }, joinText: { color: colors.ink, ...bangers(20) }, bottomBar: { backgroundColor: colors.surface, flexDirection: "row", paddingBottom: 10, paddingHorizontal: 10, paddingTop: 9 }, navItem: { alignItems: "center", borderRadius: 14, flex: 1, flexDirection: "row", gap: 7, justifyContent: "center", minHeight: 46 }, navActive: { backgroundColor: colors.lime }, navText: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 13 }, navTextActive: { color: colors.ink }, pressed: { opacity: 0.78, transform: [{ scale: 0.98 }] },
});

const bangersLayout = StyleSheet.create({
  brand: { flex: 1 },
  brandText: { flex: 1 },
  buttonText: { alignSelf: "stretch", textAlign: "center" },
});

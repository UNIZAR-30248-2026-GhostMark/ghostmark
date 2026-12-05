import { useFocusEffect } from "@react-navigation/native";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Animated, Image, Pressable, StyleSheet, Text, View } from "react-native";

import { ApiError } from "../api/client";
import { getMyGames, getMyMissionCard, type MissionCard } from "../api/game";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import { colors } from "../theme/colors";
import { bangers } from "../theme/bangers";
import type { RootStackParamList } from "../types/navigation";
import { clearCaughtSeen, hasSeenCaught } from "../utils/caughtSeen";

type Props = NativeStackScreenProps<RootStackParamList, "MissionCard">;

export function MissionCardScreen({ navigation, route }: Props) {
  const { gameId, revealOnce } = route.params;
  const [card, setCard] = useState<MissionCard>();
  const [error, setError] = useState<string>();
  const [attempt, setAttempt] = useState(0);
  const flip = useMemo(() => new Animated.Value(0), []);
  const latestCardRequest = useRef(0);

  const loadCard = useCallback(() => {
    const request = ++latestCardRequest.current;
    let active = true;
    const isLatest = () => active && request === latestCardRequest.current;
    getMyMissionCard(gameId).then(async (result) => {
      if (!isLatest()) return;
      // El eliminado ve «Te han cazado» la primera vez que abre la carta (R11-25).
      if (result.estado === "ELIMINADO" && !(await hasSeenCaught(gameId))) {
        if (isLatest()) navigation.navigate("Caught", { gameId, ...(result.disputarHasta ? { disputarHasta: result.disputarHasta } : {}) });
      }
      if (!isLatest()) return;
      // Vivo otra vez tras una anulación (11b.3): si lo vuelven a eliminar, «Te han cazado» sale de nuevo.
      if (result.estado === "VIVO") void clearCaughtSeen(gameId);
      setCard(result);
      setError(undefined);
    }).catch(async (requestError: unknown) => {
      if (!isLatest()) return;
      // Si la partida se ha cerrado mientras tanto, se lleva al jugador a la pantalla de fin.
      if (requestError instanceof ApiError && requestError.code === "PARTIDA_NO_EN_JUEGO") {
        const closed = await getMyGames().then((games) => games.find((game) => game.id === gameId && game.estado === "CERRADA")).catch(() => undefined);
        if (!isLatest()) return;
        if (closed) { navigation.replace("GameEnded", { game: closed }); return; }
      }
      if (!isLatest()) return;
      setError(requestError instanceof ApiError ? requestError.message : "No hemos podido cargar tu carta. Comprueba la conexión e inténtalo de nuevo.");
    });
    return () => { active = false; };
  }, [gameId, navigation]);

  // Se recarga al volver a la carta, por ejemplo tras eliminar a tu objetivo.
  useFocusEffect(loadCard);
  useEffect(() => (attempt > 0 ? loadCard() : undefined), [attempt, loadCard]);

  function reveal(value: number) {
    Animated.timing(flip, { duration: 170, toValue: value, useNativeDriver: true }).start();
  }

  // Tras un acierto con herencia, la carta nueva gira sola una vez (UI11). Se espera a la carta
  // recargada al volver: la que había en pantalla es la del objetivo anterior.
  const pendingReveal = useRef(false);
  const flipBack = useRef<ReturnType<typeof setTimeout>>(undefined);
  useEffect(() => {
    if (!revealOnce) return;
    pendingReveal.current = true;
    navigation.setParams({ revealOnce: false });
  }, [navigation, revealOnce]);
  useEffect(() => {
    if (!pendingReveal.current || !card) return;
    pendingReveal.current = false;
    if (card.estado !== "VIVO" || isLastAlive(card)) return;
    reveal(1);
    flipBack.current = setTimeout(() => reveal(0), 1600);
  }, [card]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => () => clearTimeout(flipBack.current), []);

  const spectator = card?.estado === "ELIMINADO";
  const lastAlive = card ? isLastAlive(card) : false;
  const unavailable = card?.noDisponible ?? null;
  const hunting = Boolean(card) && !spectator && !lastAlive;
  const hasDisputeMarker = Boolean(card && (card.disputaAbierta || card.disputasPorArbitrar > 0));
  const compactDisputeControls = Boolean(hasDisputeMarker && !spectator && !lastAlive);

  // El horario de una partida queda congelado al arrancar. Al recuperar el foco se consulta
  // de inmediato; mientras está abierta solo cambia al comenzar o acabar una franja de 30 min.
  useEffect(() => {
    if (!hunting) return undefined;
    const now = Date.now();
    const refreshAt = (Math.floor(now / 1_800_000) + 1) * 1_800_000 + 2_000;
    const timer = setTimeout(() => setAttempt((value) => value + 1), refreshAt - now);
    return () => clearTimeout(timer);
  }, [card, hunting]);

  // Mientras corre el plazo de disputa de la última eliminación, la partida sigue en juego
  // (R12-25, R12-30): se vuelve a pedir la carta cada minuto y, al cerrarse, va a la pantalla de fin.
  useEffect(() => {
    if (!lastAlive) return undefined;
    const timer = setInterval(() => setAttempt((value) => value + 1), 60_000);
    return () => clearInterval(timer);
  }, [lastAlive]);

  return <Screen padded={false}><View style={styles.screen}>
    <View style={styles.content}>
      <View style={styles.topNavigation}>
        <Pressable accessibilityLabel="Volver a mis partidas" accessibilityRole="button" onPress={() => navigation.reset({ index: 0, routes: [{ name: "Home" }] })} style={styles.homeButton}>
          <Text style={styles.homeButtonText}>←</Text>
        </Pressable>
        <Tabs gameId={gameId} navigation={navigation} spectator={spectator} />
      </View>
      {spectator ? null : <Text style={styles.objectiveLabel}>Tu objetivo</Text>}
      {error ? <View style={styles.errorState}>
        <Text accessibilityLiveRegion="polite" style={styles.error}>{error}</Text>
        <PrimaryButton onPress={() => { setError(undefined); setAttempt((value) => value + 1); }}>REINTENTAR</PrimaryButton>
      </View> : card && spectator ? <SpectatorCard showHint={!card.bloqueadoPorDisputa} /> : card && lastAlive ? <LastAliveCard /> : card && unavailable ? <DormantCard card={card} /> : card ? <Pressable
        accessibilityHint="Mantén pulsada la carta para ver el objetivo y la misión"
        accessibilityLabel="Carta de misión"
        accessibilityRole="button"
        onPressIn={() => reveal(1)}
        onPressOut={() => reveal(0)}
        style={[styles.card, compactDisputeControls && styles.cardCompact]}
      >
        <Animated.View style={[styles.cardFace, { opacity: flip.interpolate({ inputRange: [0, 0.42, 0.58, 1], outputRange: [1, 0, 0, 0] }), transform: [{ perspective: 850 }, { rotateY: flip.interpolate({ inputRange: [0, 1], outputRange: ["0deg", "90deg"] }) }] }]}>
          <HiddenCard />
        </Animated.View>
        <Animated.View style={[styles.cardFace, { opacity: flip.interpolate({ inputRange: [0, 0.42, 0.58, 1], outputRange: [0, 0, 0, 1] }), transform: [{ perspective: 850 }, { rotateY: flip.interpolate({ inputRange: [0, 1], outputRange: ["-90deg", "0deg"] }) }] }]}>
          <RevealedCard card={card} />
        </Animated.View>
      </Pressable> : <View style={styles.loadingCard}><Text style={styles.loading}>CARGANDO TU CARTA…</Text></View>}
    </View>
    {/* El espectador ya no tiene código ni objetivo; el último vivo, nadie a quien eliminar (R11-26). */}
    {spectator ? (hasDisputeMarker && card ? <View style={styles.footer}><DisputeMarker card={card} onPress={() => navigation.navigate("DisputeList", { gameId })} /></View> : null) : <View style={[styles.footer, compactDisputeControls && styles.footerCompact]}>
      {hasDisputeMarker && card ? <DisputeMarker card={card} compact={compactDisputeControls} onPress={() => navigation.navigate("DisputeList", { gameId })} /> : null}
      <Pressable accessibilityRole="button" onPress={() => navigation.navigate("LifeCode", { gameId })} style={[styles.codeButton, compactDisputeControls && styles.compactButton]}><Text style={[styles.codeText, compactDisputeControls && styles.compactButtonText]}>MI CÓDIGO</Text></Pressable>
      {lastAlive ? null : <><Pressable accessibilityLabel="Eliminar objetivo" accessibilityRole="button" disabled={Boolean(unavailable) || card?.bloqueadoPorDisputa} onPress={() => navigation.navigate("Eliminate", { gameId, targetAlias: card?.aliasObjetivo, attemptsLeft: card?.intentosRestantes, ...(card?.bloqueadoPorDisputa ? { blockedByDispute: true } : {}), blockedUntil: card?.bloqueadoHasta })} style={[styles.removeButton, compactDisputeControls && styles.compactButton, unavailable && styles.removeDisabled, card?.bloqueadoPorDisputa && styles.removeBlocked]}><Text style={[styles.removeText, compactDisputeControls && styles.compactButtonText, unavailable && styles.removeDisabledText]}>ELIMINAR</Text></Pressable>{unavailable ? <Text accessibilityLiveRegion="polite" style={styles.unavailableHint}>{unavailable.motivo === "CAZADOR" ? "Estás en horario lectivo" : "Tu objetivo está en horario lectivo"}</Text> : null}</>}
    </View>}
  </View></Screen>;
}

function DisputeMarker({ card, compact = false, onPress }: { card: MissionCard; compact?: boolean; onPress: () => void }) {
  const pending = card.disputasPorArbitrar ?? 0;
  const arbitration = pending > 0;
  const title = arbitration ? `${pending} ${pending === 1 ? "DISPUTA POR ARBITRAR" : "DISPUTAS POR ARBITRAR"}` : "DISPUTA ABIERTA";
  const detail = arbitration ? "Tu decisión está pendiente" : "Consulta su estado";
  return <Pressable accessibilityHint="Abre la lista de disputas de esta partida" accessibilityLabel={title} accessibilityRole="button" onPress={onPress} style={[styles.disputeMarker, compact && styles.compactMarker, arbitration ? styles.arbitrationMarker : styles.openDisputeMarker]}>
    <Text adjustsFontSizeToFit minimumFontScale={0.72} numberOfLines={1} style={[styles.disputeMarkerTitle, compact && styles.compactMarkerTitle, arbitration && styles.arbitrationMarkerText]}>{title}</Text>
    <Text style={[styles.disputeMarkerDetail, compact && styles.compactMarkerDetail, arbitration && styles.arbitrationMarkerDetail]}>{detail} · VER DISPUTAS</Text>
  </Pressable>;
}

// Sin objetivo ni misión y aún vivo: no queda nadie más en juego.
function isLastAlive(card: MissionCard) {
  return card.estado === "VIVO" && card.aliasObjetivo === null && card.mision === null;
}

function Tabs({ gameId, navigation, spectator }: { gameId: string; navigation: Props["navigation"]; spectator: boolean }) {
  return <View style={styles.tabs}>
    <View style={[styles.tabOn, spectator && styles.tabOnSpectator]}><Text style={styles.tabOnText}>MISIÓN</Text></View>
    <Pressable accessibilityLabel="Ir al feed" accessibilityRole="button" onPress={() => navigation.navigate("Feed", { gameId, isPlayer: true })} style={styles.tab}><Text style={styles.tabText}>Feed</Text></Pressable>
    <Pressable accessibilityLabel="Ir a la pestaña Partida" accessibilityRole="button" onPress={() => navigation.navigate("GameTab", { gameId })} style={styles.tab}><Text style={styles.tabText}>Partida</Text></Pressable>
  </View>;
}

const OUTLINE = [[-3, 0], [3, 0], [0, -3], [0, 3], [-2, -2], [2, -2], [-2, 2], [2, 2], [0, 5]] as const;

function SpectatorCard({ showHint = true }: { showHint?: boolean }) {
  return <>
    <View accessibilityLabel="Eres espectador" style={[styles.card, styles.spectatorCard]}>
      <Image source={require("../../assets/ghosts/fantasma-ko-gris.png")} style={styles.spectatorGhost} />
      <View style={styles.spectatorTitleWrap}>
        {OUTLINE.map(([x, y]) => <Text accessibilityElementsHidden aria-hidden importantForAccessibility="no-hide-descendants" key={`${x},${y}`} style={[styles.spectatorTitle, styles.spectatorOutline, { transform: [{ translateX: x }, { translateY: y }] }]}>ERES ESPECTADOR</Text>)}
        <Text style={styles.spectatorTitle}>ERES ESPECTADOR</Text>
      </View>
    </View>
    {showHint ? <Text style={styles.spectatorHint}>Sigue la partida en Feed y en Partida hasta el final.</Text> : null}
  </>;
}

function LastAliveCard() {
  return <View style={[styles.card, styles.cardFace, styles.cardFront, styles.lastAliveCard]}>
    <View style={styles.objectiveTag}><Text style={styles.objectiveTagText}>Objetivo</Text></View>
    <Text style={styles.lastAliveTitle}>ESPERANDO EL PLAZO DE DISPUTA</Text>
    <Text style={styles.lastAliveText}>Eres la última persona en juego. Si nadie disputa, la partida se cierra en unos minutos.</Text>
  </View>;
}

function DormantCard({ card }: { card: MissionCard }) {
  const unavailable = card.noDisponible!;
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 15_000);
    return () => clearInterval(timer);
  }, []);
  const minutes = Math.max(0, Math.ceil((Date.parse(unavailable.disponibleEn) - now) / 60_000));
  const remaining = minutes >= 60
    ? `${Math.floor(minutes / 60)} H ${minutes % 60 === 0 ? "" : `${minutes % 60} `}MIN`
    : `${minutes} MIN`;
  const title = unavailable.motivo === "CAZADOR" ? "Estás en clase" : `${card.aliasObjetivo ?? "Tu objetivo"} está en clase`;
  return <View accessibilityLabel={`${title}. Disponible en ${remaining}`} style={[styles.card, styles.dormantCard]}>
    <View style={styles.dormantInner}>
      <Image accessibilityLabel="Fantasma dormido" source={require("../../assets/ghosts/fantasma-dormido.png")} style={styles.dormantGhost} />
      <Text style={styles.dormantTitle}>{title}</Text>
      <Text adjustsFontSizeToFit minimumFontScale={0.65} numberOfLines={2} style={styles.dormantCountdown}>DISPONIBLE EN {remaining}</Text>
    </View>
  </View>;
}

function HiddenCard() {
  return <View style={styles.cardBack}>
    <View style={styles.innerFrame}>
      <View pointerEvents="none" style={styles.rays}>{Array.from({ length: 18 }, (_, index) => <View key={index} style={[styles.ray, { transform: [{ rotate: `${index * 20}deg` }] }]} />)}</View>
      <View style={styles.targetCircle} />
      <Image accessibilityLabel="Carta boca abajo" source={require("../../assets/ghosts/fantasma-picaro.png")} style={styles.ghost} />
      <View style={styles.holdPrompt}><Text style={styles.holdText}>Mantén pulsado para ver</Text></View>
    </View>
  </View>;
}

function RevealedCard({ card }: { card: MissionCard }) {
  return <View style={styles.cardFront}>
    <View style={styles.objectiveTag}><Text style={styles.objectiveTagText}>Objetivo</Text></View>
    <Text adjustsFontSizeToFit minimumFontScale={0.4} numberOfLines={1} style={styles.targetName}>{card.aliasObjetivo?.toUpperCase() ?? "CUENTA ELIMINADA"}</Text>
    <View style={styles.ruleDivider} />
    <View style={styles.missionTag}><Text style={styles.missionTagText}>Misión</Text></View>
    <Text adjustsFontSizeToFit minimumFontScale={0.35} numberOfLines={5} style={styles.missionText}>{card.mision?.toUpperCase() ?? "SIN MISIÓN"}</Text>
  </View>;
}

const styles = StyleSheet.create({
  screen: { backgroundColor: colors.background, flex: 1 },
  content: { alignItems: "center", flex: 1, paddingHorizontal: 24, paddingTop: 18 },
  topNavigation: { alignItems: "center", flexDirection: "row", gap: 8, width: "100%" },
  homeButton: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 2, height: 45, justifyContent: "center", width: 45 },
  homeButtonText: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 27, lineHeight: 32, marginTop: -2 },
  tabs: { backgroundColor: colors.ink, borderRadius: 15, flex: 1, flexDirection: "row", height: 49, padding: 4 },
  tab: { alignItems: "center", flex: 1, justifyContent: "center" },
  tabOn: { alignItems: "center", backgroundColor: colors.white, borderColor: colors.ink, borderRadius: 11, borderWidth: 2, boxShadow: `0px 3px 0px ${colors.border}`, flex: 1, justifyContent: "center" },
  tabText: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 14 },
  tabOnSpectator: { backgroundColor: "#8E80AE" },
  tabOnText: { alignSelf: "stretch", color: colors.ink, ...bangers(19), letterSpacing: 0.5, textAlign: "center" },
  objectiveLabel: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 16, marginTop: 22 },
  card: { height: 392, marginTop: 12, position: "relative", transform: [{ rotate: "2deg" }], width: 286 },
  cardCompact: { height: 342 },
  cardFace: { ...StyleSheet.absoluteFill, backfaceVisibility: "hidden", borderColor: colors.ink, borderRadius: 28, borderWidth: 4, boxShadow: `0px 8px 0px ${colors.ink}`, overflow: "hidden" },
  spectatorCard: { backgroundColor: "#4A3A66", borderColor: colors.ink, borderRadius: 26, borderWidth: 3, boxShadow: "0px 8px 16px -6px rgba(8, 2, 16, 0.75)", marginTop: 34, overflow: "hidden", transform: [{ rotate: "1deg" }] },
  spectatorGhost: { height: 200, left: 24, opacity: 0.55, position: "absolute", resizeMode: "contain", top: 40, width: 204 },
  spectatorTitleWrap: { bottom: 32, left: 0, position: "absolute", right: 0 },
  spectatorTitle: { color: "#C9BEE3", ...bangers(36), textAlign: "center" },
  spectatorOutline: { color: colors.ink, left: 0, position: "absolute", right: 0, top: 0 },
  spectatorHint: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 16, lineHeight: 22, marginTop: 28, paddingHorizontal: 12, textAlign: "center" },
  lastAliveCard: { position: "relative" },
  lastAliveTitle: { color: colors.ink, ...bangers(34), letterSpacing: 0.4, lineHeight: 38, marginTop: 24 },
  lastAliveText: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 15, lineHeight: 21, marginTop: 12 },
  dormantCard: { backgroundColor: "#453566", borderColor: colors.ink, borderRadius: 28, borderWidth: 4, boxShadow: `0px 8px 0px ${colors.ink}`, minHeight: 348, overflow: "hidden", transform: [{ rotate: "2deg" }] },
  dormantInner: { alignItems: "center", borderColor: "#A69AC5", borderRadius: 21, borderStyle: "dashed", borderWidth: 3, flex: 1, margin: 11, paddingBottom: 14, paddingHorizontal: 16, paddingTop: 16 },
  dormantGhost: { height: 166, resizeMode: "contain", width: 194 },
  dormantTitle: { color: colors.text, fontFamily: "ZenMaruBold", fontSize: 15, marginTop: 8, textAlign: "center" },
  dormantCountdown: { color: colors.white, ...bangers(29), letterSpacing: 0.3, lineHeight: 38, marginTop: 8, minHeight: 76, textAlign: "center", textShadowColor: colors.ink, textShadowOffset: { height: 2, width: 1 }, textShadowRadius: 0 },
  loadingCard: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 28, borderWidth: 3, height: 392, justifyContent: "center", marginTop: 12, width: 286 },
  loading: { color: colors.lime, ...bangers(25) },
  errorState: { flex: 1, gap: 20, justifyContent: "center", width: "100%" },
  error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 14, lineHeight: 21, textAlign: "center" },
  cardBack: { backgroundColor: colors.white, flex: 1, padding: 10 },
  innerFrame: { alignItems: "center", backgroundColor: "#7E3BC1", borderColor: "#E7DFFF", borderRadius: 22, borderWidth: 2, flex: 1, justifyContent: "center", overflow: "hidden" },
  rays: { ...StyleSheet.absoluteFill, alignItems: "center", justifyContent: "center" },
  ray: { backgroundColor: "rgba(230, 215, 255, 0.35)", height: 520, position: "absolute", width: 7 },
  targetCircle: { backgroundColor: "#F35A65", borderColor: colors.ink, borderRadius: 999, borderWidth: 3, height: 180, position: "absolute", width: 180 },
  ghost: { height: 190, resizeMode: "contain", transform: [{ translateY: -5 }], width: 182, zIndex: 2 },
  holdPrompt: { backgroundColor: colors.ink, borderRadius: 14, bottom: 18, paddingHorizontal: 18, paddingVertical: 10, position: "absolute" },
  holdText: { color: colors.white, fontFamily: "ZenMaruBold", fontSize: 12 },
  cardFront: { backgroundColor: colors.white, flex: 1, paddingHorizontal: 20, paddingTop: 22 },
  objectiveTag: { alignSelf: "flex-start", backgroundColor: colors.textMuted, borderColor: colors.ink, borderRadius: 9, borderWidth: 2, paddingHorizontal: 12, paddingVertical: 5 },
  objectiveTagText: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11 },
  targetName: { color: colors.ink, ...bangers(55), height: 76, letterSpacing: 1, marginTop: 16, width: "100%" },
  ruleDivider: { backgroundColor: colors.ink, height: 3, marginTop: 10, opacity: 0.2, width: "100%" },
  missionTag: { alignSelf: "flex-start", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 9, borderWidth: 2, marginTop: 17, paddingHorizontal: 12, paddingVertical: 5 },
  missionTagText: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11 },
  missionText: { color: colors.ink, flex: 1, ...bangers(31), letterSpacing: 0.4, lineHeight: 34, marginTop: 12 },
  footer: { gap: 13, paddingBottom: 10, paddingHorizontal: 24, paddingTop: 8 },
  footerCompact: { gap: 8, paddingBottom: 7, paddingTop: 4 },
  disputeMarker: { alignItems: "center", backgroundColor: colors.danger, borderColor: colors.ink, borderRadius: 13, borderWidth: 2, paddingHorizontal: 12, paddingVertical: 8 },
  compactMarker: { paddingVertical: 5 },
  openDisputeMarker: { backgroundColor: colors.danger },
  arbitrationMarker: { backgroundColor: colors.lime },
  disputeMarkerTitle: { alignSelf: "stretch", color: colors.ink, ...bangers(19), letterSpacing: 0.5, textAlign: "center" },
  disputeMarkerDetail: { color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 11, marginTop: 2, textAlign: "center" },
  compactMarkerTitle: { ...bangers(17) },
  compactMarkerDetail: { fontSize: 10, marginTop: 0 },
  arbitrationMarkerText: { color: colors.ink },
  arbitrationMarkerDetail: { color: colors.ink },
  codeButton: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 15, borderWidth: 3, boxShadow: `0px 5px 0px ${colors.ink}`, paddingVertical: 12 },
  codeText: { alignSelf: "stretch", color: colors.text, ...bangers(21), letterSpacing: 0.7, textAlign: "center" },
  removeButton: { alignItems: "center", backgroundColor: colors.danger, borderColor: colors.ink, borderRadius: 15, borderWidth: 3, boxShadow: `0px 5px 0px ${colors.border}`, paddingVertical: 10 },
  compactButton: { borderRadius: 12, paddingVertical: 7 },
  compactButtonText: { ...bangers(18) },
  removeText: { alignSelf: "stretch", color: colors.ink, ...bangers(21), letterSpacing: 0.7, textAlign: "center" },
  removeDisabled: { backgroundColor: "#5C4D78", boxShadow: `0px 5px 0px ${colors.ink}` },
  removeDisabledText: { color: "#C1B8D4" },
  unavailableHint: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 12, paddingTop: 4, textAlign: "center" },
  removeBlocked: { backgroundColor: "#7A6A91", opacity: 0.8 },
});

import { createNavigationContainerRef, DarkTheme, NavigationContainer } from "@react-navigation/native";
import { createNativeStackNavigator } from "@react-navigation/native-stack";
import { useCallback, useEffect, useRef, useState } from "react";
import { Alert, Linking, Text, View } from "react-native";

import { getCurrentAccount, nextAccountScreen, restoreSession, setSessionExpiredHandler } from "../api/auth";
import { getMyGames } from "../api/game";
import { ApiStatusScreen } from "../screens/ApiStatusScreen";
import { AvailabilityConsentScreen } from "../screens/AvailabilityConsentScreen";
import { CreateGameDataScreen } from "../screens/CreateGameDataScreen";
import { CreateGameRulesScreen } from "../screens/CreateGameRulesScreen";
import { CreateGameMissionsScreen } from "../screens/CreateGameMissionsScreen";
import { CreateGameZonesScreen } from "../screens/CreateGameZonesScreen";
import { ReviewAiMissionsScreen } from "../screens/ReviewAiMissionsScreen";
import { FriendsScreen } from "../screens/FriendsScreen";
import { InviteFriendsScreen } from "../screens/InviteFriendsScreen";
import { GameInvitationScreen } from "../screens/GameInvitationScreen";
import { InvitationDetailScreen } from "../screens/InvitationDetailScreen";
import { GameCancelledScreen } from "../screens/GameCancelledScreen";
import { OutOfGameScreen } from "../screens/OutOfGameScreen";
import { GameNormsScreen } from "../screens/GameNormsScreen";
import { GameStartedScreen } from "../screens/GameStartedScreen";
import { GameEndedScreen } from "../screens/GameEndedScreen";
import { WrappedScreen } from "../screens/WrappedScreen";
import { GameTabScreen } from "../screens/GameTabScreen";
import { SafeZonesMapScreen } from "../screens/SafeZonesMapScreen";
import { MissionCardScreen } from "../screens/MissionCardScreen";
import { LifeCodeScreen } from "../screens/LifeCodeScreen";
import { EliminateScreen } from "../screens/EliminateScreen";
import { EliminationSuccessScreen } from "../screens/EliminationSuccessScreen";
import { CaughtScreen } from "../screens/CaughtScreen";
import { OpenDisputeScreen } from "../screens/OpenDisputeScreen";
import { DisputeScreen } from "../screens/DisputeScreen";
import { DisputeListScreen } from "../screens/DisputeListScreen";
import { ReportListScreen } from "../screens/ReportListScreen";
import { ReportScreen } from "../screens/ReportScreen";
import { FeedScreen } from "../screens/FeedScreen";
import { ShareGameScreen } from "../screens/ShareGameScreen";
import { ScanInvitationScreen } from "../screens/ScanInvitationScreen";
import { WaitingRoomScreen } from "../screens/WaitingRoomScreen";
import { createInvitationInbox } from "../utils/invitation";
import { serverWakeupMessage, useServerWakeupNotice } from "../utils/serverWakeup";
import { HomeScreen, openGame } from "../screens/HomeScreen";
import { LocationConsentScreen } from "../screens/LocationConsentScreen";
import { ProfileScreen } from "../screens/ProfileScreen";
import { SignInScreen } from "../screens/SignInScreen";
import { ScheduleScreen } from "../screens/ScheduleScreen";
import { WelcomeScreen } from "../screens/WelcomeScreen";
import { colors } from "../theme/colors";
import { typography } from "../theme/typography";
import { PrimaryButton } from "../components/PrimaryButton";
import { Screen } from "../components/Screen";
import type { RootStackParamList } from "../types/navigation";
import { listenForNotificationResponses, requestAndRegisterNotifications } from "../notifications/notificationService";
import { notificationDestination, type NotificationData } from "../utils/notificationRouting";

const Stack = createNativeStackNavigator<RootStackParamList>();
const navigationRef = createNavigationContainerRef<RootStackParamList>();

const navigationTheme = {
  ...DarkTheme,
  colors: {
    ...DarkTheme.colors,
    background: colors.background,
    card: colors.background,
    text: colors.text,
    border: colors.border,
    primary: colors.lime,
  },
};

export function RootNavigator() {
  const [initialRoute, setInitialRoute] = useState<"SignIn" | "Home" | "LocationConsent" | "AvailabilityConsent">();
  const [error, setError] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const invitations = useRef(createInvitationInbox());
  const notificationsForAccount = useRef<string | undefined>(undefined);
  const showServerWakeupNotice = useServerWakeupNotice(!initialRoute && !error, attempt);

  const openPendingInvitation = useCallback(() => {
    if (!navigationRef.isReady()) return;
    const screen = navigationRef.getCurrentRoute()?.name;
    const ready = Boolean(getCurrentAccount()) && nextAccountScreen() === "Home"
      && screen !== "Welcome" && screen !== "SignIn";
    const code = invitations.current.take(ready);
    if (code) navigationRef.navigate("GameInvitation", { code });
  }, []);

  const openNotification = useCallback((data: NotificationData) => {
    if (!navigationRef.isReady()) return;
    const destination = notificationDestination(data);
    if (destination.screen === "Home") navigationRef.navigate("Home");
    else if (destination.screen === "Game") {
      // Como al tocarla en Inicio: la cerrada abre el fin (el Wrapped es opcional desde ella, R12-86),
      // la cancelada su pantalla, la que está en inscripción la sala de espera y el jugador su carta.
      void getMyGames()
        .then((games) => {
          const game = games.find((item) => item.id === destination.gameId);
          if (!navigationRef.isReady()) return;
          if (game) openGame(navigationRef, game);
          else navigationRef.navigate("Home");
        })
        .catch(() => {
          if (navigationRef.isReady()) navigationRef.navigate("Home");
        });
    }
    else if (destination.screen === "Dispute") navigationRef.navigate("Dispute", { gameId: destination.gameId, disputeId: destination.disputeId });
    else if (destination.screen === "DisputeList") navigationRef.navigate("DisputeList", { gameId: destination.gameId });
    else navigationRef.navigate("MissionCard", { gameId: destination.gameId });
  }, []);

  const prepareNotifications = useCallback(() => {
    const account = getCurrentAccount();
    if (!account) { notificationsForAccount.current = undefined; return; }
    if (notificationsForAccount.current === account.id) return;
    notificationsForAccount.current = account.id;
    void requestAndRegisterNotifications();
  }, []);

  useEffect(() => {
    let active = true;
    let receivedLiveLink = false;
    const receive = (url: string) => {
      invitations.current.receive(url);
      openPendingInvitation();
    };
    const subscription = Linking.addEventListener("url", ({ url }) => {
      receivedLiveLink = true;
      receive(url);
    });
    void Linking.getInitialURL().then((url) => {
      if (active && url && !receivedLiveLink) receive(url);
    }).catch(() => undefined);
    return () => { active = false; subscription.remove(); };
  }, [openPendingInvitation]);

  useEffect(() => listenForNotificationResponses(openNotification), [openNotification]);

  useEffect(() => {
    setSessionExpiredHandler(() => {
      if (navigationRef.isReady()) {
        navigationRef.reset({ index: 0, routes: [{ name: "SignIn" }] });
        Alert.alert("Sesión caducada", "Vuelve a iniciar sesión para continuar.");
      }
    });
    return () => setSessionExpiredHandler(undefined);
  }, []);

  useEffect(() => {
    let active = true;
    restoreSession().then((restored) => {
      if (active) setInitialRoute(restored ? nextAccountScreen() : "SignIn");
    }).catch(() => { if (active) setError(true); });
    return () => { active = false; };
  }, [attempt]);

  if (!initialRoute) {
    return <Screen><View style={{ flex: 1, gap: 20, justifyContent: "center" }}>
      <Text style={[typography.body, { color: colors.text, textAlign: "center" }]}>{error ? "No se ha podido recuperar la sesión. Comprueba tu conexión." : "Recuperando sesión…"}</Text>
      {showServerWakeupNotice ? <Text accessibilityLiveRegion="polite" style={[typography.body, { color: colors.textMuted, fontSize: 12, textAlign: "center" }]}>{serverWakeupMessage}</Text> : null}
      {error ? <PrimaryButton onPress={() => { setError(false); setAttempt((value) => value + 1); }}>REINTENTAR</PrimaryButton> : null}
    </View></Screen>;
  }
  return (
    <NavigationContainer ref={navigationRef} theme={navigationTheme} onReady={() => { openPendingInvitation(); prepareNotifications(); }} onStateChange={() => { openPendingInvitation(); prepareNotifications(); }}>
      <Stack.Navigator initialRouteName={initialRoute} screenOptions={{ headerShown: false, animation: "fade" }}>
        <Stack.Screen name="Welcome" component={WelcomeScreen} />
        <Stack.Screen name="SignIn" component={SignInScreen} />
        <Stack.Screen name="Schedule" component={ScheduleScreen} />
        <Stack.Screen name="LocationConsent" component={LocationConsentScreen} />
        <Stack.Screen name="AvailabilityConsent" component={AvailabilityConsentScreen} />
        <Stack.Screen name="Profile" component={ProfileScreen} />
        <Stack.Screen name="Home" component={HomeScreen} />
        <Stack.Screen name="Friends" component={FriendsScreen} />
        <Stack.Screen name="InviteFriends" component={InviteFriendsScreen} />
        <Stack.Screen name="InvitationDetail" component={InvitationDetailScreen} />
        <Stack.Screen name="CreateGameData" component={CreateGameDataScreen} />
        <Stack.Screen name="CreateGameRules" component={CreateGameRulesScreen} />
        <Stack.Screen name="CreateGameMissions" component={CreateGameMissionsScreen} />
        <Stack.Screen name="CreateGameZones" component={CreateGameZonesScreen} />
        <Stack.Screen name="ReviewAiMissions" component={ReviewAiMissionsScreen} />
        <Stack.Screen name="ShareGame" component={ShareGameScreen} />
        <Stack.Screen name="GameInvitation" component={GameInvitationScreen} />
        <Stack.Screen name="GameNorms" component={GameNormsScreen} />
        <Stack.Screen name="WaitingRoom" component={WaitingRoomScreen} />
        <Stack.Screen name="GameStarted" component={GameStartedScreen} />
        <Stack.Screen name="GameTab" component={GameTabScreen} />
        <Stack.Screen name="SafeZonesMap" component={SafeZonesMapScreen} />
        <Stack.Screen name="GameEnded" component={GameEndedScreen} />
        <Stack.Screen name="Wrapped" component={WrappedScreen} />
        <Stack.Screen name="MissionCard" component={MissionCardScreen} />
        <Stack.Screen name="LifeCode" component={LifeCodeScreen} />
        <Stack.Screen name="Eliminate" component={EliminateScreen} />
        <Stack.Screen name="EliminationSuccess" component={EliminationSuccessScreen} />
        <Stack.Screen name="Caught" component={CaughtScreen} />
        <Stack.Screen name="OpenDispute" component={OpenDisputeScreen} />
        <Stack.Screen name="Dispute" component={DisputeScreen} />
        <Stack.Screen name="DisputeList" component={DisputeListScreen} />
        <Stack.Screen name="Report" component={ReportScreen} />
        <Stack.Screen name="ReportList" component={ReportListScreen} />
        <Stack.Screen name="Feed" component={FeedScreen} />
        <Stack.Screen name="GameCancelled" component={GameCancelledScreen} />
        <Stack.Screen name="OutOfGame" component={OutOfGameScreen} />
        <Stack.Screen name="ScanInvitation" component={ScanInvitationScreen} />
        <Stack.Screen name="ApiStatus" component={ApiStatusScreen} />
      </Stack.Navigator>
    </NavigationContainer>
  );
}

import { Ionicons } from "@expo/vector-icons";
import type { NativeStackScreenProps } from "@react-navigation/native-stack";
import { useEffect, useState } from "react";
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from "react-native";

import { ApiError } from "../api/client";
import { getReports, markReportsSeen } from "../api/game";
import { Screen } from "../components/Screen";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import type { Report } from "../types/game";
import type { RootStackParamList } from "../types/navigation";
import { reportHeading, reportLabel, reportMeta } from "../utils/report";

type Props = NativeStackScreenProps<RootStackParamList, "ReportList">;

export function ReportListScreen({ navigation, route }: Props) {
  const [items, setItems] = useState<Report[]>();
  const [error, setError] = useState<string>();
  useEffect(() => {
    let active = true;
    void getReports(route.params.gameId).then((reports) => {
      if (!active) return;
      setItems(reports);
      // Abrir la lista los marca como vistos y el contador de «Tareas de máster» vuelve a 0 (R12-75).
      if (reports.some((report) => !report.visto)) void markReportsSeen(route.params.gameId).catch(() => undefined);
    }).catch((requestError: unknown) => { if (active) setError(requestError instanceof ApiError ? requestError.message : "No hemos podido cargar los reportes."); });
    return () => { active = false; };
  }, [route.params.gameId]);
  return <Screen><View style={styles.screen}>
    <View style={styles.header}><Pressable accessibilityLabel="Volver" accessibilityRole="button" onPress={() => navigation.goBack()} style={styles.back}><Ionicons color={colors.text} name="arrow-back" size={23} /></Pressable><Text adjustsFontSizeToFit minimumFontScale={0.65} numberOfLines={1} style={styles.title}>REPORTES</Text></View>
    <Text style={styles.hint}>Solo los ves tú. Decide fuera de la app o expulsando al jugador.</Text>
    {error ? <Text style={styles.error}>{error}</Text> : !items ? <ActivityIndicator color={colors.lime} size="large" style={styles.loading} /> : items.length === 0 ? <Text style={styles.empty}>Nadie ha reportado nada en esta partida.</Text>
      : <ScrollView contentContainerStyle={styles.list}>{items.map((report) => <View key={report.id} style={styles.item}>
        <View style={styles.itemTop}><Text style={styles.label}>{reportLabel(report)}</Text>{!report.visto ? <Text style={styles.new}>NUEVO</Text> : null}</View>
        <Text style={styles.itemTitle}>{reportHeading(report)}</Text>
        <Text style={styles.itemText}>{report.texto}</Text>
        <Text style={styles.itemMeta}>{reportMeta(report)}</Text>
      </View>)}</ScrollView>}
  </View></Screen>;
}

const styles = StyleSheet.create({
  screen: { flex: 1 }, header: { alignItems: "center", flexDirection: "row", gap: 13 }, back: { alignItems: "center", backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 12, borderWidth: 3, height: 44, justifyContent: "center", width: 44 }, title: { color: colors.text, flex: 1, minWidth: 0, ...bangers(29), lineHeight: 37, paddingTop: 4 },
  hint: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 13, lineHeight: 19, marginTop: 18, textAlign: "center" }, loading: { marginTop: 70 }, error: { color: colors.danger, fontFamily: "ZenMaruBold", marginTop: 50, textAlign: "center" }, empty: { color: colors.textMuted, fontFamily: "ZenMaruBold", marginTop: 60, textAlign: "center" },
  list: { gap: 12, paddingBottom: 20, paddingTop: 18 }, item: { backgroundColor: colors.surfaceRaised, borderColor: colors.border, borderRadius: 14, borderWidth: 3, padding: 15 }, itemTop: { alignItems: "center", flexDirection: "row", justifyContent: "space-between" },
  label: { color: colors.lime, fontFamily: "ZenMaruBold", fontSize: 11 }, new: { backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 7, borderWidth: 1, color: colors.ink, fontFamily: "ZenMaruBold", fontSize: 9, overflow: "hidden", paddingHorizontal: 7, paddingVertical: 3 },
  itemTitle: { color: colors.text, ...bangers(21), lineHeight: 28, marginTop: 6 }, itemText: { color: colors.text, fontFamily: "ZenMaru", fontSize: 14, lineHeight: 20, marginTop: 6 }, itemMeta: { color: colors.textMuted, fontFamily: "ZenMaruBold", fontSize: 11, marginTop: 9 },
});

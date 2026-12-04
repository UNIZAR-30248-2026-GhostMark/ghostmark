import { Ionicons } from "@expo/vector-icons";
import { useState } from "react";
import { ActivityIndicator, Pressable, StyleSheet, Text, View } from "react-native";

import { ApiError } from "../api/client";
import { addFriend, removeFriend } from "../api/friends";
import { useFriends } from "../hooks/useFriends";
import { bangers } from "../theme/bangers";
import { colors } from "../theme/colors";
import { validateAlias } from "../utils/accountValidation";
import { ConfirmDialog } from "./ConfirmDialog";
import { FormTextInput } from "./FormTextInput";
import { FriendRow } from "./FriendRow";
import { PrimaryButton } from "./PrimaryButton";

export function FriendsList() {
  const { friends, setFriends, status, reload } = useFriends();
  const [showForm, setShowForm] = useState(false);
  const [alias, setAlias] = useState("");
  const [toRemove, setToRemove] = useState<string>();
  const [busy, setBusy] = useState(false);
  const [addError, setAddError] = useState<string>();
  const [removeError, setRemoveError] = useState<string>();

  function toggleForm() {
    setShowForm(!showForm);
    setAlias("");
    setAddError(undefined);
  }

  async function add() {
    if (busy || status !== "loaded") return;
    const value = alias.trim();
    const validationError = validateAlias(value);
    if (validationError) {
      setAddError(validationError);
      return;
    }
    setBusy(true);
    setAddError(undefined);
    try {
      const friend = await addFriend(value);
      setFriends((items) => [...items.filter((item) => item.alias !== friend.alias), friend]
        .sort((a, b) => a.alias.localeCompare(b.alias, "es", { sensitivity: "base" })));
      toggleForm();
    } catch (error) {
      setAddError(error instanceof ApiError ? error.message : "No hemos podido añadir al amigo. Inténtalo de nuevo.");
      if (error instanceof ApiError && error.code === "YA_ES_AMIGO") reload();
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    if (!toRemove || busy) return;
    setBusy(true);
    setRemoveError(undefined);
    try {
      await removeFriend(toRemove);
      setFriends((items) => items.filter((item) => item.alias !== toRemove));
    } catch (error) {
      setRemoveError(error instanceof ApiError ? error.message : "No hemos podido quitar al amigo. Inténtalo de nuevo.");
    } finally {
      setToRemove(undefined);
      setBusy(false);
    }
  }

  return (
    <View style={styles.section}>
      <View style={styles.header}>
        <Text accessibilityRole="header" style={styles.title}>
          {status === "loaded" ? `TUS AMIGOS · ${friends.length}` : "TUS AMIGOS"}
        </Text>
        <Pressable
          accessibilityRole="button"
          disabled={busy || status !== "loaded"}
          onPress={toggleForm}
          style={({ pressed }) => [styles.add, (pressed || busy || status !== "loaded") && styles.muted]}
        >
          <Ionicons color={colors.ink} name={showForm ? "close" : "person-add-outline"} size={18} />
          <Text style={styles.addLabel}>{showForm ? "CANCELAR" : "AÑADIR"}</Text>
        </Pressable>
      </View>
      {status === "loading" ? <ActivityIndicator accessibilityLabel="Cargando amigos" color={colors.lime} /> : null}
      {status === "error" ? (
        <View style={styles.section}>
          <Text accessibilityLiveRegion="polite" style={styles.error}>No hemos podido cargar tus amigos.</Text>
          <PrimaryButton onPress={reload}>REINTENTAR</PrimaryButton>
        </View>
      ) : null}
      {showForm ? (
        <View style={styles.section}>
          <FormTextInput
            accessibilityLabel="Alias del amigo"
            autoCapitalize="none"
            autoCorrect={false}
            editable={!busy}
            error={addError}
            label="Alias del amigo"
            onChangeText={(value) => { setAlias(value); setAddError(undefined); }}
            onSubmitEditing={add}
            returnKeyType="done"
            value={alias}
          />
          <PrimaryButton disabled={busy || status !== "loaded"} onPress={add}>AÑADIR AMIGO</PrimaryButton>
        </View>
      ) : null}
      {status === "loaded" && friends.length === 0 ? <Text style={styles.empty}>Todavía no tienes amigos añadidos.</Text> : null}
      {removeError ? <Text accessibilityLiveRegion="polite" style={styles.error}>{removeError}</Text> : null}
      {status === "loaded" ? friends.map((friend) => (
        <FriendRow alias={friend.alias} key={friend.alias}>
          <Pressable
            accessibilityLabel={`Quitar a ${friend.alias}`}
            accessibilityRole="button"
            disabled={busy}
            onPress={() => setToRemove(friend.alias)}
            style={({ pressed }) => [styles.remove, pressed && styles.muted]}
          >
            <Ionicons color={colors.textMuted} name="person-remove-outline" size={21} />
          </Pressable>
        </FriendRow>
      )) : null}
      {toRemove ? (
        <ConfirmDialog
          confirmDisabled={busy}
          confirmLabel="Quitar"
          destructive
          message={`¿Quieres quitar a ${toRemove} de tu lista de amigos?`}
          onCancel={() => { if (!busy) setToRemove(undefined); }}
          onConfirm={remove}
          title="Quitar amigo"
          visible
        />
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  section: { gap: 12 },
  header: { alignItems: "center", flexDirection: "row", gap: 10, justifyContent: "space-between" },
  title: { color: colors.text, flex: 1, ...bangers(25) },
  add: { alignItems: "center", backgroundColor: colors.lime, borderColor: colors.ink, borderRadius: 11, borderWidth: 2, flexDirection: "row", gap: 7, minHeight: 44, paddingHorizontal: 10 },
  addLabel: { color: colors.ink, ...bangers(18) },
  muted: { opacity: 0.6 },
  remove: { alignItems: "center", justifyContent: "center", minHeight: 44, minWidth: 44 },
  error: { color: colors.danger, fontFamily: "ZenMaruBold", fontSize: 14 },
  empty: { color: colors.textMuted, fontFamily: "ZenMaru", fontSize: 14 },
});

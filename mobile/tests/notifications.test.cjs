const assert = require("node:assert/strict");
const { test } = require("@jest/globals");
const { loadSource } = require("./load-source.cjs");

const notifications = loadSource("src/utils/notificationRouting.ts", require);

test("cada aviso de la 13a.1 se reconoce y se enruta sin datos sensibles", () => {
  assert.equal(notifications.notificationKinds.length, 15);
  for (const tipo of notifications.notificationKinds) {
    const data = notifications.notificationData({ tipo, partidaId: "partida-1" });
    assert.deepEqual(data, { tipo, partidaId: "partida-1", disputaId: undefined });
    const destination = notifications.notificationDestination(data);
    const expected = tipo === "JUGADOR_EXPULSADO" ? "Home" : tipo === "OBJETIVO_DISPONIBLE" ? "MissionCard" : tipo.includes("DISPUTA") || tipo === "PLAZO_DISPUTA_PROXIMO" ? "DisputeList" : "Game";
    assert.equal(destination.screen, expected);
  }
});

test("expulsión vuelve a Partidas, el objetivo disponible abre la carta y los demás abren la partida como Inicio", () => {
  assert.deepEqual(notifications.notificationDestination({ tipo: "JUGADOR_EXPULSADO", partidaId: "partida-1" }), { screen: "Home" });
  for (const tipo of ["PARTIDA_CERRADA", "PARTIDA_CANCELADA", "PARTIDA_ARRANCADA", "MISIONES_IA_PENDIENTES", "OBJETIVO_O_MISION_CAMBIADA"]) {
    assert.deepEqual(notifications.notificationDestination({ tipo, partidaId: "partida-1" }), { screen: "Game", gameId: "partida-1" });
  }
  assert.deepEqual(notifications.notificationDestination({ tipo: "OBJETIVO_DISPONIBLE", partidaId: "partida-1" }), { screen: "MissionCard", gameId: "partida-1" });
});

test("un aviso con disputa concreta abre esa disputa y uno inválido no se usa", () => {
  assert.deepEqual(
    notifications.notificationDestination({ tipo: "DISPUTA_RESUELTA", partidaId: "partida-1", disputaId: "disputa-1" }),
    { screen: "Dispute", gameId: "partida-1", disputeId: "disputa-1" },
  );
  assert.equal(notifications.notificationData({ tipo: "OBJETIVO", objetivo: "Marta" }), undefined);
  assert.deepEqual(notifications.notificationDestination({ tipo: "PARTIDA_ARRANCADA" }), { screen: "Home" });
});

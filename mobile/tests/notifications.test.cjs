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
    const expected = tipo === "JUGADOR_EXPULSADO" ? "Home" : tipo === "PARTIDA_CERRADA" ? "GameEnded" : tipo === "OBJETIVO_DISPONIBLE" ? "MissionCard" : tipo.includes("DISPUTA") || tipo === "PLAZO_DISPUTA_PROXIMO" ? "DisputeList" : "GameTab";
    assert.equal(destination.screen, expected);
  }
});

test("expulsión vuelve a Partidas, el cierre abre el fin y el objetivo disponible abre la carta", () => {
  assert.deepEqual(notifications.notificationDestination({ tipo: "JUGADOR_EXPULSADO", partidaId: "partida-1" }), { screen: "Home" });
  assert.deepEqual(notifications.notificationDestination({ tipo: "PARTIDA_CERRADA", partidaId: "partida-1" }), { screen: "GameEnded", gameId: "partida-1" });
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

export type MissionType = "BIBLIOTECA" | "IA";
export type GameResultType = "SUPERVIVIENTE" | "GANADOR" | "EMPATE";
export type GameCloseReason = "ULTIMO_SUPERVIVIENTE" | "FECHA_FIN" | "MASTER";

export type GameResult = {
  tipo: GameResultType;
  motivo: GameCloseReason;
  aliasGanadores: (string | null)[];
  eliminaciones: number;
  cerradaEn: string;
};

export type AiMissionStatus = "PROPUESTA" | "APROBADA" | "RECHAZADA";

export type AiMission = {
  id: string;
  texto: string;
  estado: AiMissionStatus;
  tanda: number;
};

export type MissionBatch = {
  tanda: number;
  misiones: AiMission[];
  descartadas: number;
  tandasRestantes: number;
};

export type GameConfiguration = {
  nombre: string;
  inicioEn: string;
  finEn: string;
  tipoMisiones: MissionType;
  plazoDisputaHoras: 2 | 6 | 12 | 24;
  entradasTardias: boolean;
  masterJuega: boolean;
};

export type Game = GameConfiguration & {
  id: string;
  estado: "EN_INSCRIPCION" | "EN_JUEGO" | "CANCELADA" | "CERRADA";
  codigoInvitacion: string;
  enlace: string;
  numInscritos: number;
  creadaEn: string;
  resultado: GameResult | null;
};

export type CancellationReason = "POCOS_JUGADORES" | "MASTER_SIN_CUENTA";

export type GameSummary = Pick<Game, "id" | "nombre" | "estado" | "inicioEn" | "finEn" | "numInscritos"> & {
  soyMaster: boolean;
  soyJugador: boolean;
  /** Estado propio desde la PBI 12a; nulo si no juego o la partida aún no arrancó. */
  miEstado?: "VIVO" | "ELIMINADO" | "ABANDONADO" | "EXPULSADO" | null;
  motivoCancelacion: CancellationReason | null;
  resultado: GameResult | null;
  /** Hay una disputa abierta en la que participa esta cuenta. */
  disputaAbierta?: boolean;
  disputasPorArbitrar?: number;
  /** Reportes que el máster aún no ha visto (12b, R12-75); 0 para los demás. */
  reportesSinVer?: number;
};

export type DisputeType = "ELIMINACION" | "NEGATIVA";
export type DisputeState = "ABIERTA" | "RESUELTA" | "SIN_OBJETO";
export type ZoneResult = "DENTRO" | "FUERA" | "NO_CONCLUYENTE";

export type Dispute = {
  id: string;
  tipo: DisputeType;
  estado: DisputeState;
  aliasCazador: string | null;
  aliasVictima: string | null;
  mision: string;
  textoApertura: string;
  textoRespuesta: string | null;
  abiertaEn: string;
  plazoHasta: string;
  soyArbitro: boolean;
  puedoResponder: boolean;
  resultadoZona: ZoneResult | null;
  razon: "CAZADOR" | "VICTIMA" | null;
  resueltaPor: "MASTER" | "SORTEADO" | "ZONA" | null;
  cerradaEn: string | null;
};
export type GameDraft = Pick<GameConfiguration, "nombre" | "inicioEn" | "finEn">;

export type Wrapped = {
  nombre: string;
  inicioEn: string;
  cerradaEn: string;
  resultado: GameResult;
  masRapida: { aliasCazador: string | null; aliasVictima: string | null; segundos: number } | null;
  misionMasDificil: { texto: string; veces: number } | null;
  datoCurioso: { desde: string; hasta: string; porcentaje: number } | null;
  podio: { puesto: number; alias: string | null; eliminaciones: number }[];
  numJugadores: number;
  misCifras: { puesto: number; eliminaciones: number; estadoFinal: "VIVO" | "ELIMINADO" | "ABANDONADO" | "EXPULSADO"; segundosVivo: number; misiones: string[] } | null;
};

/** Coordenadas del dibujo del máster; nunca representan la ubicación de un jugador. */
export type ZonePoint = { lat: number; lon: number };

export type SafeZone = {
  id?: string;
  nombre: string;
  puntos: ZonePoint[];
};

export type PublicGame = Pick<Game, "nombre" | "estado" | "inicioEn" | "finEn" | "numInscritos"> & {
  aliasMaster: string | null;
  /** Si ahora se puede entrar con el código (PBI 16): en juego, solo con entradas tardías. */
  admiteEntrada?: boolean;
};

export type ReportType = "MISION" | "JUGADOR";

/** Reporte de una misión o de un jugador (12b). Lo ve solo el máster (R12-73, R12-75). */
export type Report = {
  id: string;
  tipo: ReportType;
  aliasAutor: string | null;
  aliasReportado: string | null;
  mision: string | null;
  origenMision: "BIBLIOTECA" | "IA" | null;
  texto: string;
  creadoEn: string;
  visto: boolean;
};

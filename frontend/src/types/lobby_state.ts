import {
  CrisisType,
  GameMode,
  PolicyCard,
  PolicyType,
  Role,
  RoundRecord,
} from "./game";

export enum LobbyState {
  SETUP = "SETUP",
  CHANCELLOR_NOMINATION = "CHANCELLOR_NOMINATION",
  CHANCELLOR_VOTING = "CHANCELLOR_VOTING", // Voting on the chancellor is taking place.
  LEGISLATIVE_PRESIDENT = "LEGISLATIVE_PRESIDENT", // In the legislative phase. The president is selecting a card to discard.
  LEGISLATIVE_CHANCELLOR = "LEGISLATIVE_CHANCELLOR", // In the legislative phase. The chancellor is selecting a card to enact.
  LEGISLATIVE_PRESIDENT_VETO = "LEGISLATIVE_PRESIDENT_VETO", // Chancellor decided to initiate veto, President chooses whether to allow.
  PP_PEEK = "PRESIDENTIAL_POWER_PEEK", // President may peek at the next three cards in the deck
  PP_INVESTIGATE = "PRESIDENTIAL_POWER_INVESTIGATE", // President can investigate a party membership
  PP_EXECUTION = "PRESIDENTIAL_POWER_EXECUTION", // President may choose a player to execute
  PP_ELECTION = "PRESIDENTIAL_POWER_ELECTION", // President chooses the next president, seat continues as normal after.
  PP_BAN_CHANCELLOR = "PRESIDENTIAL_POWER_BAN_CHANCELLOR", // Epic: President blocks 1 player from being Chancellor next round
  PP_BLUE_AUDIT = "PRESIDENTIAL_POWER_BLUE_AUDIT", // Epic Blue Power: inspect top 2 cards and burn 1 or keep both
  PP_BLUE_IMMUNITY = "PRESIDENTIAL_POWER_BLUE_IMMUNITY", // Epic Blue Power: shield 1 player from next execution
  INFILTRATOR_OATH = "INFILTRATOR_OATH", // 5p Epic: Infiltrator secretly swears irreversible allegiance
  POST_LEGISLATIVE = "POST_LEGISLATIVE", // Waiting for the President to end their turn.
  LIBERAL_VICTORY_POLICY = "LIBERAL_VICTORY_POLICY", // Liberal Party won through enacting Liberal policies.
  LIBERAL_VICTORY_EXECUTION = "LIBERAL_VICTORY_EXECUTION", // Liberal Party won through executing Hitler.
  FASCIST_VICTORY_POLICY = "FASCIST_VICTORY_POLICY", // Fascist Party won through enacting Fascist policies.
  FASCIST_VICTORY_ELECTION = "FASCIST_VICTORY_ELECTION", // Fascist Party won by successfully electing Hitler chancellor.
}

export type PlayerState = {
  id?: Role;
  alive: boolean;
  investigated: boolean;
  swornAlliance?: Role;
  won?: boolean;
};

export type GameState = {
  state: LobbyState;
  lastState: LobbyState;
  playerOrder: string[];
  players: Record<string, PlayerState>;
  chancellor: string;
  president: string;
  lastChancellor: string;
  lastPresident: string;
  electionTracker: number;
  electionTrackerAdvanced: boolean;
  userVotes: Record<string, boolean>;
  liberalPolicies: number;
  fascistPolicies: number;
  drawSize: number;
  discardSize: number;
  presidentChoices?: PolicyType[];
  chancellorChoices?: PolicyType[];
  targetUser?: string;
  lastPolicy: string;
  vetoOccurred: boolean;
  peek?: PolicyType[];

  usernames?: string[];
  /** Maps from usernames to icon keys */
  icon: Record<string, string>;

  /** Server-selected dictator name for the match (Hitler) */
  dictatorName?: string;
  /** Game mode ("CLASSIC" | "EPIC") */
  gameMode?: GameMode;
  /** Current round number */
  round?: number;
  /** Number of democratic policies required to win (5 or 7) */
  liberalPoliciesToWin?: number;
  /** Number of authoritarian policies required to win (6 or 8) */
  fascistPoliciesToWin?: number;
  /** Authoritarian policies required before electing Hitler wins (3 or 5) */
  minPoliciesForHitlerWin?: number;
  /** Authoritarian policies required to unlock Veto (5 or 6) */
  vetoUnlockThreshold?: number;
  /** Server-computed rule for whether Hitler sees Fascists */
  hitlerKnowsFascists?: boolean;
  /** True when Chancellor can initiate a Veto */
  canVeto?: boolean;

  /** Detailed enacted decree cards */
  enactedLiberalPolicies?: PolicyCard[];
  enactedFascistPolicies?: PolicyCard[];
  lastPolicyCard?: PolicyCard | null;

  /** Detailed private decree cards for current actor */
  presidentChoiceCards?: PolicyCard[];
  chancellorChoiceCards?: PolicyCard[];
  peekCards?: PolicyCard[];
  auditCards?: PolicyCard[];
  presidentDiscardsRemaining?: number;

  /** Epic powers & crises */
  bannedChancellor?: string;
  protectedPlayer?: string;
  lastExecutionBlocked?: boolean;
  activeCrisis?: CrisisType;
  leakedTopPolicy?: PolicyCard | null;

  /** Urna Blindada & El Infiltrado */
  votesSecret?: boolean;
  lastVoteSecret?: boolean;
  hasLastVoteTally?: boolean;
  lastVoteYesCount?: number;
  lastVoteNoCount?: number;
  hasInfiltrator?: boolean;
  infiltratorOathPending?: boolean;
  infiltratorOathSealed?: boolean;
  revealedInfiltratorName?: string;
  revealedInfiltratorAlliance?: Role;
  blueSafeguardActive?: boolean;
  lastVoteSafeguarded?: boolean;
  openAuditDone?: boolean;
  openAuditBlueCount?: number;

  /** Libro de Actas */
  roundHistory?: RoundRecord[];
  canDeclare?: boolean;

  /** True when this state packet is a sanitized public tabletop view */
  isTableView?: boolean;
  /** Ordered list of local table players */
  localPlayers?: string[];
  /** Local players who still need to privately view their secret role */
  unseenRolePlayers?: string[];
  /** Map of local player name -> pending private action key */
  pendingLocalActions?: Record<string, string>;
  /** Remote players currently offline during the 15-minute grace period */
  disconnectedPlayers?: string[];
  /** Epoch ms when the lobby expires */
  expiresAt?: number;
  /** Reconnect token issued to remote players */
  sessionToken?: string;
};

export type PrivateViewPacket = {
  type: "private-view";
  target: string;
  unlockToken: string;
  role: Role;
  swornAlliance?: Role;
  dictatorName?: string;
  needsRoleReveal: boolean;
  pendingAction: string;
  canVeto: boolean;
  canDeclare?: boolean;
  presidentChoiceCards?: PolicyCard[];
  chancellorChoiceCards?: PolicyCard[];
  peekCards?: PolicyCard[];
  auditCards?: PolicyCard[];
  presidentDiscardsRemaining?: number;
  gameState: GameState;
};

export type StoredSession = {
  lobby: string;
  mode: "table" | "remote";
  tableToken?: string;
  name?: string;
  sessionToken?: string;
  expiresAt: number;
};

export type LobbyStatusResponse = {
  exists: boolean;
  inGame: boolean;
  canResume: boolean;
  mode?: string;
  gameMode?: GameMode;
  lobby?: string;
  playerCount?: number;
  expiresAt?: number;
  remainingMs?: number;
};


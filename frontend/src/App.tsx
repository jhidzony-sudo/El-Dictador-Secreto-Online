import React, { Component } from "react";
import "./App.css";
import "./Lobby.css";
import "./fonts.css";
import "./components/ModernUI.css";

import CustomAlert from "./custom-alert/CustomAlert";
import RoleAlert from "./custom-alert/RoleAlert";
import InfiltratorOathPrompt from "./custom-alert/InfiltratorOathPrompt";
import EventBar from "./event-bar/EventBar";

import {
  PAGE,
  MAX_FAILED_CONNECTIONS,
  SERVER_ADDRESS_HTTP,
  NEW_LOBBY,
  CHECK_LOGIN,
  LOBBY_STATUS,
  SERVER_ADDRESS,
  WEBSOCKET,
  PARAM_USERNAMES,
  LOBBY_CODE_LENGTH,
  PARAM_STATE,
  STATE_CHANCELLOR_NOMINATION,
  STATE_CHANCELLOR_VOTING,
  PARAM_PRESIDENT,
  STATE_LEGISLATIVE_PRESIDENT,
  STATE_LEGISLATIVE_CHANCELLOR,
  PARAM_PACKET_TYPE,
  PACKET_LOBBY,
  PACKET_GAME_STATE,
  PACKET_INVESTIGATION,
  PACKET_OK,
  PACKET_PRIVATE_VIEW,
  PACKET_PIN_ERROR,
  PACKET_ERROR,
  STATE_SETUP,
  STATE_POST_LEGISLATIVE,
  STATE_LEGISLATIVE_PRESIDENT_VETO,
  STATE_PP_INVESTIGATE,
  STATE_PP_EXECUTION,
  STATE_PP_ELECTION,
  STATE_PP_PEEK,
  STATE_PP_BAN_CHANCELLOR,
  STATE_PP_BLUE_AUDIT,
  STATE_PP_BLUE_IMMUNITY,
  PLAYER_IS_ALIVE,
  PARAM_TARGET,
  STATE_FASCIST_VICTORY_ELECTION,
  STATE_FASCIST_VICTORY_POLICY,
  STATE_LIBERAL_VICTORY_EXECUTION,
  STATE_LIBERAL_VICTORY_POLICY,
  WEBSOCKET_HEADER,
  DEBUG,
  PACKET_PONG,
  PING_INTERVAL,
  SERVER_PING,
  PARAM_ICON,
  PARAM_INVESTIGATION,
  STORAGE_SEEN_GUIDE_KEY,
  MAX_PLAYERS,
  LIBERAL,
} from "./constants";

import PlayerDisplay, {
  DISABLE_EXECUTED_PLAYERS,
  DISABLE_NONE,
} from "./player/PlayerDisplay";
import StatusBar from "./status-bar/StatusBar";
import Board from "./board/Board";
import VotingPrompt from "./custom-alert/VotingPrompt";
import PresidentLegislativePrompt from "./custom-alert/PresidentLegislativePrompt";
import ChancellorLegislativePrompt from "./custom-alert/ChancellorLegislativePrompt";
import VetoPrompt from "./custom-alert/VetoPrompt";
import ElectionTrackerAlert from "./custom-alert/ElectionTrackerAlert";
import PolicyEnactedAlert from "./custom-alert/PolicyEnactedAlert";
import BlueAuditPrompt from "./custom-alert/BlueAuditPrompt";
import {
  SelectBanChancellorPrompt,
  SelectBlueImmunityPrompt,
  SelectExecutionPrompt,
  SelectInvestigationPrompt,
  SelectNominationPrompt,
  SelectSpecialElectionPrompt,
} from "./custom-alert/SelectPlayerPrompt";
import ButtonPrompt from "./custom-alert/ButtonPrompt";
import PeekPrompt from "./custom-alert/PeekPrompt";
import InvestigationAlert from "./custom-alert/InvestigationAlert";
import PlayerPolicyStatus from "./util/PlayerPolicyStatus";

import VictoryFascistHeader from "./assets/victory-fascist-header.png";
import VictoryLiberalHeader from "./assets/victory-liberal-header.png";
import IconSelection from "./custom-alert/IconSelection";
import HelmetMetaData from "./util/HelmetMetaData";
import portraits, { defaultPortrait } from "./assets";
import LoginPageContent from "./LoginPageContent";
import Cookies from "js-cookie";

import QrCodeSvg from "./components/QrCodeSvg";
import HowToPlayModal from "./components/HowToPlayModal";
import SessionResumeCard from "./components/SessionResumeCard";
import LocalPlayerSetupModal from "./components/LocalPlayerSetupModal";
import TableActionDock from "./components/TableActionDock";
import ActaDrawerModal, {
  DeclarationBar,
  DecreeViewerModal,
} from "./components/ActaDrawerModal";
import GuidedCoachOverlay from "./components/GuidedCoachOverlay";
import PinPadModal, {
  TableInvestigationResult,
} from "./components/PinPadModal";

import {
  GameMode,
  GameState,
  LobbyState,
  LobbyStatusResponse,
  PolicyCard,
  PrivateViewPacket,
  Role,
  ServerRequestPayload,
  StoredSession,
  WSCommand,
  WSCommandType,
} from "./types";
import {
  clearStoredSession,
  getCrisisMeta,
  getMatchDictator,
  isVictoryState,
  loadStoredSession,
  saveStoredSession,
} from "./utils";

const EVENT_BAR_FADE_OUT_DURATION = 500;
const CUSTOM_ALERT_FADE_DURATION = 1000;

const DEFAULT_GAME_STATE: GameState = {
  liberalPolicies: 0,
  fascistPolicies: 0,
  discardSize: 0,
  drawSize: 17,
  players: {},
  playerOrder: [],
  state: LobbyState.SETUP,
  president: "",
  chancellor: "",
  electionTracker: 0,
  vetoOccurred: false,
  lastState: LobbyState.SETUP,
  lastChancellor: "",
  lastPresident: "",
  electionTrackerAdvanced: false,
  userVotes: {},
  presidentChoices: [],
  chancellorChoices: [],
  targetUser: "",
  lastPolicy: "",
  peek: [],
  icon: {},
  gameMode: "CLASSIC",
  dictatorName: "Hitler",
  enactedLiberalPolicies: [],
  enactedFascistPolicies: [],
  roundHistory: [],
  activeCrisis: "NONE",
};

const COOKIE_NAME = "name";
const COOKIE_LOBBY = "lobby";

if (DEBUG) {
  console.warn("Running in debug mode.");
}

type HomeTab = "create" | "join";

type AppState = {
  page: PAGE;
  homeTab: HomeTab;
  showGuide: boolean;
  isFirstVisitGuide: boolean;

  // Home form state
  selectedGameMode: GameMode;
  createDeviceMode: "remote" | "table";
  joinName: string;
  joinLobby: string;
  joinError: string;
  hostAlsoPlays: boolean;
  createLobbyName: string;
  hostPin: string;
  showHostPin: boolean;
  createLobbyError: string;
  creatingLobby: boolean;

  // Auto-resume banner state
  resumeSession: StoredSession | null;
  resumeStatus: LobbyStatusResponse | null;
  resumingSession: boolean;

  // Active session identity
  isTableMode: boolean;
  tableToken: string;
  sessionToken: string;
  expiresAt: number;
  name: string;
  lobby: string;
  lobbyFromURL: boolean;

  // Lobby state
  lobbyGameMode: GameMode;
  usernames: string[];
  icons: { [key: string]: string };
  localPlayers: string[];
  disconnectedPlayers: string[];
  showAddLocalModal: boolean;
  editingIconForPlayer: string;

  // Game state
  gameState: GameState;
  lastState: any;
  liberalPolicies: number;
  fascistPolicies: number;
  electionTracker: number;
  showVotes: boolean;
  drawDeckSize: number;
  discardDeckSize: number;

  // Epic UX modals & interactive guide
  guidedMode: boolean;
  guidedMatchKey: string;
  showActaModal: boolean;
  actaInitialTab: "gaceta" | "acta";
  viewingDecree: PolicyCard | null;
  showCrisisModal: boolean;
  remoteDeclaredClaim: string | null;

  // Table Mode PIN privacy state
  pinModalOpen: boolean;
  pinTarget: string;
  pinActionHint: string;
  pinViewIntent: "ACTION" | "VIEW_ROLE";
  pinUnlocking: boolean;
  pinError: string;
  pinErrorSeq: number;
  privateView: PrivateViewPacket | null;
  tableInvestigationResult: TableInvestigationResult | null;
  awaitingTableInvestigation: boolean;

  // UI feedback & animations
  snackbarMessage: string;
  showAlert: boolean;
  alertContent: JSX.Element;
  showEventBar: boolean;
  eventBarMessage: string;
  statusBarText: string;
  allAnimationsFinished: boolean;
};

const defaultAppState: AppState = {
  page: PAGE.LOGIN,
  homeTab: "create",
  showGuide: false,
  isFirstVisitGuide: false,

  selectedGameMode: "CLASSIC",
  createDeviceMode: "remote",
  joinName: "",
  joinLobby: "",
  joinError: "",
  hostAlsoPlays: true,
  createLobbyName: "",
  hostPin: "",
  showHostPin: false,
  createLobbyError: "",
  creatingLobby: false,

  resumeSession: null,
  resumeStatus: null,
  resumingSession: false,

  isTableMode: false,
  tableToken: "",
  sessionToken: "",
  expiresAt: 0,
  name: "",
  lobby: "",
  lobbyFromURL: false,

  lobbyGameMode: "CLASSIC",
  usernames: [],
  icons: {},
  localPlayers: [],
  disconnectedPlayers: [],
  showAddLocalModal: false,
  editingIconForPlayer: "",

  gameState: DEFAULT_GAME_STATE,
  lastState: {},
  liberalPolicies: 0,
  fascistPolicies: 0,
  electionTracker: 0,
  showVotes: false,
  drawDeckSize: 17,
  discardDeckSize: 0,

  guidedMode: false,
  guidedMatchKey: "",
  showActaModal: false,
  actaInitialTab: "gaceta",
  viewingDecree: null,
  showCrisisModal: false,
  remoteDeclaredClaim: null,

  pinModalOpen: false,
  pinTarget: "",
  pinActionHint: "",
  pinViewIntent: "ACTION",
  pinUnlocking: false,
  pinError: "",
  pinErrorSeq: 0,
  privateView: null,
  tableInvestigationResult: null,
  awaitingTableInvestigation: false,

  snackbarMessage: "",
  showAlert: false,
  alertContent: <div />,
  showEventBar: false,
  eventBarMessage: "",
  statusBarText: "---",
  allAnimationsFinished: true,
};

class App extends Component<{}, AppState> {
  websocket?: WebSocket = undefined;
  failedConnections: number = 0;
  pingInterval?: NodeJS.Timeout = undefined;
  reconnectTimeout?: NodeJS.Timeout = undefined;
  reconnectOnConnectionClosed: boolean = true;
  snackbarMessages: number = 0;
  animationQueue: (() => void)[] = [];
  okMessageListeners: (() => void)[] = [];
  allAnimationsFinished: boolean = true;
  gameOver: boolean = false;
  pendingHostLocalAdd: { name: string; pin: string } | null = null;

  constructor(props: any) {
    super(props);

    const savedName = Cookies.get(COOKIE_NAME) || "";
    const savedLobby = Cookies.get(COOKIE_LOBBY) || "";
    const urlParams = new URLSearchParams(window.location.search);
    const urlLobby = urlParams.get("lobby");
    const hasUrlLobby = Boolean(urlLobby && urlLobby.trim().length > 0);

    let hasSeenGuide = false;
    try {
      hasSeenGuide =
        window.localStorage.getItem(STORAGE_SEEN_GUIDE_KEY) === "1";
    } catch (_e) {
      hasSeenGuide = true;
    }

    this.state = {
      ...defaultAppState,
      homeTab: hasUrlLobby ? "join" : "create",
      showGuide: !hasSeenGuide,
      isFirstVisitGuide: !hasSeenGuide,
      joinName: savedName,
      joinLobby: hasUrlLobby
        ? urlLobby!.trim().toUpperCase().slice(0, LOBBY_CODE_LENGTH)
        : savedLobby,
      lobbyFromURL: hasUrlLobby,
      createLobbyName: savedName,
    };

    this.onWebSocketClose = this.onWebSocketClose.bind(this);
    this.openRemoteWebSocket = this.openRemoteWebSocket.bind(this);
    this.openTableWebSocket = this.openTableWebSocket.bind(this);
    this.onClickLeaveLobby = this.onClickLeaveLobby.bind(this);
    this.onClickCopy = this.onClickCopy.bind(this);
    this.onClickStartGame = this.onClickStartGame.bind(this);
    this.sendWSCommand = this.sendWSCommand.bind(this);
    this.sendDelegatedCommand = this.sendDelegatedCommand.bind(this);
    this.showSnackBar = this.showSnackBar.bind(this);
    this.onAnimationFinish = this.onAnimationFinish.bind(this);
    this.onGameStateChanged = this.onGameStateChanged.bind(this);
    this.hideAlertAndFinish = this.hideAlertAndFinish.bind(this);
    this.addAnimationToQueue = this.addAnimationToQueue.bind(this);
    this.clearAnimationQueue = this.clearAnimationQueue.bind(this);
    this.queueAlert = this.queueAlert.bind(this);
    this.showChangeIconAlert = this.showChangeIconAlert.bind(this);
    this.updateChangeIconAlert = this.updateChangeIconAlert.bind(this);
    this.onClickChangeIcon = this.onClickChangeIcon.bind(this);
    this.handleLockTable = this.handleLockTable.bind(this);
    this.handleAckRoleReveal = this.handleAckRoleReveal.bind(this);
    this.handleSubmitPin = this.handleSubmitPin.bind(this);
    this.handleCloseGuide = this.handleCloseGuide.bind(this);
    this.handleResumeSession = this.handleResumeSession.bind(this);
    this.handleDiscardSession = this.handleDiscardSession.bind(this);

    // Wake backend early
    fetch(SERVER_ADDRESS_HTTP + SERVER_PING).catch(() => {});
  }

  componentDidMount() {
    this.checkStoredSessionForResume();
  }

  componentWillUnmount() {
    if (this.pingInterval) {
      clearInterval(this.pingInterval);
    }
    if (this.reconnectTimeout) {
      clearTimeout(this.reconnectTimeout);
    }
    if (this.websocket) {
      this.reconnectOnConnectionClosed = false;
      this.websocket.close();
    }
  }

  /////////// Session Persistence & Resume

  async checkStoredSessionForResume() {
    const stored = loadStoredSession();
    if (!stored) {
      return;
    }
    if (stored.expiresAt && stored.expiresAt <= Date.now()) {
      clearStoredSession();
      return;
    }
    try {
      const params = new URLSearchParams();
      params.set("lobby", stored.lobby);
      if (stored.mode === "table" && stored.tableToken) {
        params.set("tableToken", stored.tableToken);
      } else if (stored.mode === "remote" && stored.name) {
        params.set("name", stored.name);
        if (stored.sessionToken) {
          params.set("token", stored.sessionToken);
        }
      } else {
        clearStoredSession();
        return;
      }

      const res = await fetch(
        `${SERVER_ADDRESS_HTTP}${LOBBY_STATUS}?${params.toString()}`
      );
      if (!res.ok) {
        return;
      }
      const data: LobbyStatusResponse = await res.json();
      if (data.exists && data.canResume) {
        this.setState({
          resumeSession: stored,
          resumeStatus: data,
        });
      } else {
        clearStoredSession();
      }
    } catch (_err) {
      // Ignore network hiccup on initial check
    }
  }

  handleResumeSession() {
    const session = this.state.resumeSession;
    if (!session) return;
    this.setState({ resumingSession: true });
    if (session.mode === "table" && session.tableToken) {
      this.openTableWebSocket(
        session.lobby,
        session.tableToken,
        session.expiresAt
      );
    } else if (session.mode === "remote" && session.name) {
      this.openRemoteWebSocket(
        session.name,
        session.lobby,
        session.sessionToken
      );
    }
  }

  handleDiscardSession() {
    clearStoredSession();
    this.setState({
      resumeSession: null,
      resumeStatus: null,
      resumingSession: false,
    });
  }

  handleCloseGuide() {
    try {
      window.localStorage.setItem(STORAGE_SEEN_GUIDE_KEY, "1");
    } catch (_e) {
      // ignore
    }
    this.setState({ showGuide: false, isFirstVisitGuide: false });
  }

  /////////// Server Communication

  async tryCreateTableLobby(mode: GameMode): Promise<Response> {
    return fetch(
      SERVER_ADDRESS_HTTP +
        NEW_LOBBY +
        "?format=json&mode=" +
        encodeURIComponent(mode)
    );
  }

  async tryLogin(name: string, lobby: string, token?: string) {
    let url =
      SERVER_ADDRESS_HTTP +
      CHECK_LOGIN +
      "?name=" +
      encodeURIComponent(name) +
      "&lobby=" +
      encodeURIComponent(lobby);
    if (token) {
      url += "&token=" + encodeURIComponent(token);
    }
    return fetch(url);
  }

  private attachWebSocket(ws: WebSocket, onOpenExtra?: () => void) {
    this.websocket = ws;
    this.reconnectOnConnectionClosed = true;

    ws.onopen = () => {
      this.failedConnections = 0;
      if (onOpenExtra) {
        onOpenExtra();
      }
    };
    ws.onmessage = (msg) => this.onWebSocketMessage(msg);
    ws.onclose = () => this.onWebSocketClose();

    if (this.pingInterval) {
      clearInterval(this.pingInterval);
    }
    this.pingInterval = setInterval(() => {
      if (this.websocket && this.websocket.readyState === WebSocket.OPEN) {
        this.sendWSCommand({ command: WSCommandType.PING });
      }
    }, PING_INTERVAL);
  }

  private closeExistingWebSocket() {
    if (this.reconnectTimeout) {
      clearTimeout(this.reconnectTimeout);
      this.reconnectTimeout = undefined;
    }
    if (this.websocket) {
      this.websocket.onclose = () => {};
      this.websocket.close();
      this.websocket = undefined;
    }
  }

  openTableWebSocket(lobby: string, tableToken: string, expiresAt?: number) {
    const url =
      WEBSOCKET_HEADER +
      SERVER_ADDRESS +
      WEBSOCKET +
      "?lobby=" +
      encodeURIComponent(lobby) +
      "&mode=table&tableToken=" +
      encodeURIComponent(tableToken);

    this.closeExistingWebSocket();

    const ws = new WebSocket(url);
    const nextExpires = expiresAt || Date.now() + 15 * 60 * 1000;
    saveStoredSession({
      lobby,
      mode: "table",
      tableToken,
      expiresAt: nextExpires,
    });

    if (this.state.page === PAGE.LOGIN) {
      this.setState({ page: PAGE.LOBBY });
    }
    this.setState({
      isTableMode: true,
      tableToken,
      sessionToken: "",
      expiresAt: nextExpires,
      name: "",
      lobby,
      usernames: [],
      localPlayers: [],
      disconnectedPlayers: [],
      createLobbyError: "",
      creatingLobby: false,
      resumingSession: false,
      resumeSession: null,
      resumeStatus: null,
    });

    this.attachWebSocket(ws, () => {
      if (this.pendingHostLocalAdd) {
        const hostPlayer = this.pendingHostLocalAdd;
        this.pendingHostLocalAdd = null;
        this.sendWSCommand({
          command: WSCommandType.ADD_LOCAL_PLAYER,
          target: hostPlayer.name,
          pin: hostPlayer.pin,
        });
      }
    });
    return true;
  }

  openRemoteWebSocket(name: string, lobby: string, sessionToken?: string) {
    let url =
      WEBSOCKET_HEADER +
      SERVER_ADDRESS +
      WEBSOCKET +
      "?name=" +
      encodeURIComponent(name) +
      "&lobby=" +
      encodeURIComponent(lobby);
    if (sessionToken) {
      url += "&token=" + encodeURIComponent(sessionToken);
    }

    this.closeExistingWebSocket();

    const ws = new WebSocket(url);
    if (this.state.page === PAGE.LOGIN) {
      this.setState({ page: PAGE.LOBBY });
    }
    this.setState({
      isTableMode: false,
      tableToken: "",
      sessionToken: sessionToken !== undefined ? sessionToken : this.state.sessionToken,
      name,
      lobby,
      usernames: [],
      joinError: "",
      createLobbyError: "",
      creatingLobby: false,
      resumingSession: false,
      resumeSession: null,
      resumeStatus: null,
    });

    this.attachWebSocket(ws);
    return true;
  }

  onWebSocketClose() {
    if (this.pingInterval) {
      clearInterval(this.pingInterval);
    }

    if (
      this.reconnectOnConnectionClosed &&
      this.failedConnections < MAX_FAILED_CONNECTIONS
    ) {
      if (this.failedConnections >= 1) {
        this.showSnackBar(
          "Se perdió la conexión con el servidor: reintentando..."
        );
      }
      this.failedConnections += 1;
      const retryDelay = Math.min(3000, this.failedConnections * 700);
      this.reconnectTimeout = setTimeout(() => {
        if (!this.reconnectOnConnectionClosed) return;
        if (this.state.isTableMode) {
          this.openTableWebSocket(
            this.state.lobby,
            this.state.tableToken,
            this.state.expiresAt
          );
        } else {
          this.openRemoteWebSocket(
            this.state.name,
            this.state.lobby,
            this.state.sessionToken
          );
        }
      }, retryDelay);
    } else if (this.reconnectOnConnectionClosed) {
      this.setState({
        joinName: this.state.name,
        joinLobby: this.state.lobby,
        joinError: "Desconectado de la sala.",
        page: PAGE.LOGIN,
        pinModalOpen: false,
        privateView: null,
        tableInvestigationResult: null,
      });
      this.clearAnimationQueue();
      this.checkStoredSessionForResume();
    } else {
      if (!this.gameOver) {
        this.setState({
          page: PAGE.LOGIN,
          joinName: this.state.name,
          joinLobby: this.state.lobby,
          joinError: "",
          pinModalOpen: false,
          privateView: null,
          tableInvestigationResult: null,
        });
        this.clearAnimationQueue();
      }
    }
  }

  async onWebSocketMessage(msg: MessageEvent) {
    this.failedConnections = 0;
    const message = JSON.parse(msg.data);
    if (DEBUG) {
      console.log(message);
    }

    switch (message[PARAM_PACKET_TYPE]) {
      case PACKET_LOBBY: {
        const isTable =
          typeof message.isTableView === "boolean"
            ? message.isTableView
            : this.state.isTableMode;
        const usernames: string[] = message[PARAM_USERNAMES] || [];
        const icons: Record<string, string> = message[PARAM_ICON] || {};
        const localPlayers: string[] = Array.isArray(message.localPlayers)
          ? message.localPlayers
          : [];
        const disconnectedPlayers: string[] = Array.isArray(
          message.disconnectedPlayers
        )
          ? message.disconnectedPlayers
          : [];
        const expiresAt: number =
          typeof message.expiresAt === "number"
            ? message.expiresAt
            : Date.now() + 15 * 60 * 1000;
        const sessionToken: string =
          typeof message.sessionToken === "string"
            ? message.sessionToken
            : this.state.sessionToken;
        const lobbyGameMode: GameMode =
          message.gameMode === "EPIC" ? "EPIC" : "CLASSIC";

        if (isTable && this.state.tableToken) {
          saveStoredSession({
            lobby: this.state.lobby,
            mode: "table",
            tableToken: this.state.tableToken,
            expiresAt,
          });
        } else if (!isTable && this.state.name) {
          saveStoredSession({
            lobby: this.state.lobby,
            mode: "remote",
            name: this.state.name,
            sessionToken,
            expiresAt,
          });
        }

        const editingTarget =
          this.state.editingIconForPlayer &&
          usernames.includes(this.state.editingIconForPlayer)
            ? this.state.editingIconForPlayer
            : "";

        this.setState(
          {
            isTableMode: isTable,
            lobbyGameMode,
            usernames,
            icons,
            localPlayers,
            disconnectedPlayers,
            expiresAt,
            sessionToken,
            editingIconForPlayer: editingTarget,
            page: PAGE.LOBBY,
          },
          () => {
            if (!isTable) {
              if (
                icons[this.state.name] === defaultPortrait &&
                !this.state.showAlert
              ) {
                this.showChangeIconAlert(this.state.name);
              } else if (this.state.showAlert) {
                this.updateChangeIconAlert(this.state.name);
              }
            } else if (editingTarget && this.state.showAlert) {
              this.updateChangeIconAlert(editingTarget, true);
            }
          }
        );
        break;
      }

      case PACKET_GAME_STATE: {
        const isTable =
          typeof message.isTableView === "boolean"
            ? message.isTableView
            : this.state.isTableMode;
        const localPlayers: string[] = Array.isArray(message.localPlayers)
          ? message.localPlayers
          : this.state.localPlayers;
        const disconnectedPlayers: string[] = Array.isArray(
          message.disconnectedPlayers
        )
          ? message.disconnectedPlayers
          : [];
        const expiresAt: number =
          typeof message.expiresAt === "number"
            ? message.expiresAt
            : Date.now() + 15 * 60 * 1000;
        const sessionToken: string =
          typeof message.sessionToken === "string"
            ? message.sessionToken
            : this.state.sessionToken;
        const incomingMode: GameMode =
          message.gameMode === "EPIC"
            ? "EPIC"
            : message.gameMode === "CLASSIC"
            ? "CLASSIC"
            : this.state.lobbyGameMode;

        const enteringNewGame =
          this.state.page !== PAGE.GAME ||
          this.state.gameState.state === LobbyState.SETUP;

        if (isTable && this.state.tableToken) {
          saveStoredSession({
            lobby: this.state.lobby,
            mode: "table",
            tableToken: this.state.tableToken,
            expiresAt,
          });
        } else if (!isTable && this.state.name) {
          saveStoredSession({
            lobby: this.state.lobby,
            mode: "remote",
            name: this.state.name,
            sessionToken,
            expiresAt,
          });
        }

        if (message !== this.state.gameState) {
          this.onGameStateChanged(message);
        }

        const nextMatchKey = `${this.state.lobby}-${Date.now()}`;
        const victory = isVictoryState(message.state);
        if (victory) {
          this.setState((prev) => ({
            isTableMode: isTable,
            lobbyGameMode: incomingMode,
            localPlayers,
            disconnectedPlayers,
            expiresAt,
            sessionToken,
            gameState: message,
            page: PAGE.GAME,
            showAddLocalModal: false,
            pinModalOpen: false,
            privateView: null,
            tableInvestigationResult: null,
            pinUnlocking: false,
            guidedMode: enteringNewGame
              ? incomingMode === "EPIC"
              : prev.guidedMode,
            guidedMatchKey: enteringNewGame ? nextMatchKey : prev.guidedMatchKey,
            remoteDeclaredClaim:
              message.state !== LobbyState.POST_LEGISLATIVE
                ? null
                : prev.remoteDeclaredClaim,
          }));
        } else {
          this.setState((prev) => ({
            isTableMode: isTable,
            lobbyGameMode: incomingMode,
            localPlayers,
            disconnectedPlayers,
            expiresAt,
            sessionToken,
            gameState: message,
            page: PAGE.GAME,
            showAddLocalModal: false,
            guidedMode: enteringNewGame
              ? incomingMode === "EPIC"
              : prev.guidedMode,
            guidedMatchKey: enteringNewGame ? nextMatchKey : prev.guidedMatchKey,
            remoteDeclaredClaim:
              message.state !== LobbyState.POST_LEGISLATIVE
                ? null
                : prev.remoteDeclaredClaim,
          }));
        }
        break;
      }

      case PACKET_PRIVATE_VIEW: {
        this.setState({
          privateView: message as PrivateViewPacket,
          pinModalOpen: true,
          pinTarget: message.target || this.state.pinTarget,
          pinUnlocking: false,
          pinError: "",
        });
        break;
      }

      case PACKET_PIN_ERROR: {
        this.setState((prev) => ({
          pinUnlocking: false,
          pinError: message.message || "PIN incorrecto. Intenta de nuevo.",
          pinErrorSeq: prev.pinErrorSeq + 1,
        }));
        break;
      }

      case PACKET_ERROR: {
        this.setState({ pinUnlocking: false });
        this.showSnackBar(
          message.message || "No se pudo completar la acción."
        );
        break;
      }

      case PACKET_OK: {
        for (let i = 0; i < this.okMessageListeners.length && i < 1; i++) {
          this.okMessageListeners[i]();
        }
        this.okMessageListeners = [];
        break;
      }

      case PACKET_INVESTIGATION: {
        const party = message[PARAM_INVESTIGATION];
        const target = message[PARAM_TARGET];
        if (this.state.isTableMode) {
          this.setState({
            pinModalOpen: true,
            privateView: null,
            awaitingTableInvestigation: false,
            tableInvestigationResult: {
              party,
              target,
              actor: message.actor,
            },
          });
        } else {
          this.queueAlert(
            <InvestigationAlert
              party={party}
              target={target}
              hideAlert={this.hideAlertAndFinish}
            />,
            false
          );
        }
        break;
      }

      case PACKET_PONG:
      default:
        break;
    }
  }

  sendWSCommand(request: ServerRequestPayload) {
    const data: WSCommand = this.state.isTableMode
      ? {
          ...request,
          lobby: this.state.lobby,
          tableToken: this.state.tableToken,
        }
      : {
          ...request,
          name: this.state.name,
          lobby: this.state.lobby,
        };

    if (DEBUG) {
      console.log(JSON.stringify(data));
    }
    if (this.websocket && this.websocket.readyState === WebSocket.OPEN) {
      this.websocket.send(JSON.stringify(data));
    } else {
      this.showSnackBar(
        "No se pudo conectar con el servidor. Espera un momento e inténtalo de nuevo."
      );
    }
  }

  sendDelegatedCommand(request: ServerRequestPayload) {
    const pv = this.state.privateView;
    if (!pv || !this.state.isTableMode) {
      return;
    }

    const data: WSCommand = {
      ...request,
      lobby: this.state.lobby,
      tableToken: this.state.tableToken,
      actor: pv.target,
      unlockToken: pv.unlockToken,
    };

    if (this.websocket && this.websocket.readyState === WebSocket.OPEN) {
      this.websocket.send(JSON.stringify(data));
    } else {
      this.showSnackBar("Sin conexión con el servidor.");
      return;
    }

    if (request.command === WSCommandType.GET_INVESTIGATION) {
      this.setState({
        privateView: null,
        awaitingTableInvestigation: true,
      });
      return;
    }

    // Keep table unlocked when President declares during POST_LEGISLATIVE (still needs END_TERM)
    if (
      request.command === WSCommandType.REGISTER_DECLARATION &&
      pv.target === pv.gameState.president
    ) {
      this.showSnackBar("Declaración registrada en el Libro de Actas.");
      return;
    }

    // Keep table unlocked on 1st of 2 president discards during EMERGENCY_DRAW (4 -> 3 cards)
    if (request.command === WSCommandType.REGISTER_PRESIDENT_CHOICE) {
      const cardsLen =
        (pv.gameState.presidentChoiceCards &&
          pv.gameState.presidentChoiceCards.length) ||
        (pv.presidentChoiceCards && pv.presidentChoiceCards.length) ||
        (pv.gameState.presidentChoices &&
          pv.gameState.presidentChoices.length) ||
        3;
      const discardsLeft =
        typeof pv.gameState.presidentDiscardsRemaining === "number"
          ? pv.gameState.presidentDiscardsRemaining
          : typeof pv.presidentDiscardsRemaining === "number"
          ? pv.presidentDiscardsRemaining
          : Math.max(1, cardsLen - 2);
      if (discardsLeft > 1) {
        return;
      }
    }

    this.setState({
      privateView: null,
      tableInvestigationResult: null,
      awaitingTableInvestigation: false,
      pinModalOpen: false,
      pinTarget: "",
      pinError: "",
      pinUnlocking: false,
    });
    this.sendWSCommand({ command: WSCommandType.LOCK_TABLE });
  }

  handleSubmitPin(target: string, pin: string) {
    this.setState({ pinUnlocking: true, pinError: "" });
    this.sendWSCommand({
      command: WSCommandType.UNLOCK_PLAYER,
      target,
      pin,
    });
  }

  handleAckRoleReveal(actor: string, unlockToken: string) {
    this.sendWSCommand({
      command: WSCommandType.ACK_ROLE_REVEAL,
      actor,
      unlockToken,
    });
    this.setState({
      privateView: null,
      tableInvestigationResult: null,
      awaitingTableInvestigation: false,
      pinModalOpen: false,
      pinTarget: "",
      pinError: "",
      pinUnlocking: false,
    });
  }

  handleLockTable() {
    if (this.state.privateView) {
      this.sendWSCommand({ command: WSCommandType.LOCK_TABLE });
    }
    this.setState({
      privateView: null,
      tableInvestigationResult: null,
      awaitingTableInvestigation: false,
      pinModalOpen: false,
      pinTarget: "",
      pinError: "",
      pinUnlocking: false,
    });
  }

  /////////// Top Bar & Mode Picker Helpers

  renderModePicker(
    currentMode: GameMode,
    onSelect: (mode: GameMode) => void,
    readOnly = false
  ) {
    return (
      <div className="mode-picker" role="radiogroup" aria-label="Modo de juego">
        <button
          type="button"
          role="radio"
          aria-checked={currentMode === "CLASSIC"}
          disabled={readOnly}
          className={
            "mode-option" + (currentMode === "CLASSIC" ? " active" : "")
          }
          onClick={() => !readOnly && onSelect("CLASSIC")}
        >
          <strong>Clásico</strong>
          <span>5 Azules / 6 Rojas · ~15–25 min</span>
        </button>
        <button
          type="button"
          role="radio"
          aria-checked={currentMode === "EPIC"}
          disabled={readOnly}
          className={"mode-option" + (currentMode === "EPIC" ? " active" : "")}
          onClick={() => !readOnly && onSelect("EPIC")}
        >
          <strong>Épico: Conspiración</strong>
          <span>
            7 Azules / 8 Rojas · Poderes azules y rojos en 5+ jug. · Crisis ·
            Actas · ~35–55 min
          </span>
        </button>
      </div>
    );
  }

  renderTopBar() {
    const isGame = this.state.page === PAGE.GAME;
    const isLobby = this.state.page === PAGE.LOBBY;
    const showLobbyCode = isLobby || isGame;
    const activeMode: GameMode = isGame
      ? this.state.gameState.gameMode || this.state.lobbyGameMode
      : this.state.lobbyGameMode;
    const dictatorName = isGame
      ? getMatchDictator(
          this.state.gameState.playerOrder,
          this.state.gameState.dictatorName
        )
      : "";
    const contradictionCount = (this.state.gameState.roundHistory || []).filter(
      (r) => r.contradiction
    ).length;

    return (
      <header className="app-topbar">
        <div className="topbar-brand">EL DICTADOR SECRETO</div>
        <div className="topbar-pills">
          {(isLobby || isGame) && (
            <span
              className={
                "mode-badge " + (activeMode === "EPIC" ? "epic" : "classic")
              }
            >
              {activeMode === "EPIC" ? "Épico" : "Clásico"}
            </span>
          )}
          {isGame && (
            <span className="dictator-pill">Dictador: {dictatorName}</span>
          )}
          {showLobbyCode && this.state.lobby && (
            <span className="code-pill">Sala: {this.state.lobby}</span>
          )}
          {isGame && (
            <>
              <button
                type="button"
                className="topbar-btn"
                onClick={() =>
                  this.setState({
                    showActaModal: true,
                    actaInitialTab: contradictionCount > 0 ? "acta" : "gaceta",
                  })
                }
              >
                📜 Acta{contradictionCount > 0 ? " ⚠️" : ""}
              </button>
              <button
                type="button"
                className={
                  "topbar-btn" + (this.state.guidedMode ? " guide-active" : "")
                }
                onClick={() =>
                  this.setState((prev) => ({ guidedMode: !prev.guidedMode }))
                }
              >
                🧭 Guía: {this.state.guidedMode ? "ON" : "OFF"}
              </button>
            </>
          )}
          <button
            type="button"
            className="topbar-btn"
            onClick={() =>
              this.setState({ showGuide: true, isFirstVisitGuide: false })
            }
            aria-label="Cómo jugar"
          >
            {isGame ? "?" : "? Cómo jugar"}
          </button>
        </div>
      </header>
    );
  }

  /////////// Home / Login Page

  shouldJoinButtonBeEnabled() {
    return (
      this.state.joinLobby.trim().length === LOBBY_CODE_LENGTH &&
      this.state.joinName.trim().length > 0
    );
  }

  shouldCreateTableButtonBeEnabled() {
    if (this.state.creatingLobby) {
      return false;
    }
    if (this.state.createDeviceMode === "remote") {
      return this.state.createLobbyName.trim().length > 0;
    }
    if (!this.state.hostAlsoPlays) {
      return true;
    }
    return (
      this.state.createLobbyName.trim().length > 0 &&
      /^\d{4}$/.test(this.state.hostPin)
    );
  }

  onClickJoin = () => {
    const lobbyCode = this.state.joinLobby.trim().toUpperCase();
    const playerName = this.state.joinName.trim();
    const stored = loadStoredSession();
    const matchingToken =
      stored &&
      stored.mode === "remote" &&
      stored.lobby === lobbyCode &&
      stored.name === playerName
        ? stored.sessionToken
        : undefined;

    this.setState({ joinError: "Conectando..." });
    this.tryLogin(playerName, lobbyCode, matchingToken)
      .then((response) => {
        if (!response.ok) {
          if (response.status === 404) {
            this.setState({ joinError: "No se encontró la sala." });
          } else if (response.status === 403) {
            this.setState({
              joinError: `Ya hay un jugador llamado '${playerName}' en esta sala.`,
            });
          } else if (response.status === 488) {
            this.setState({
              joinError: "La sala tiene una partida en curso.",
            });
          } else if (response.status === 489) {
            this.setState({ joinError: "La sala está llena." });
          } else {
            this.setState({
              joinError:
                "Hubo un error al conectar con el servidor. Inténtalo de nuevo.",
            });
          }
        } else {
          Cookies.set(COOKIE_NAME, playerName, { expires: 7 });
          Cookies.set(COOKIE_LOBBY, lobbyCode);
          this.openRemoteWebSocket(playerName, lobbyCode, matchingToken);
        }
      })
      .catch(() => {
        this.setState({
          joinError:
            "Hubo un error al contactar con el servidor. Espera e inténtalo de nuevo.",
        });
      });
  };

  onClickCreateTableLobby = () => {
    if (!this.shouldCreateTableButtonBeEnabled()) return;
    const hostName = this.state.createLobbyName.trim();
    const hostPin = this.state.hostPin;
    const chosenMode = this.state.selectedGameMode;
    const isPersonalDevice = this.state.createDeviceMode === "remote";

    this.setState({
      createLobbyError: isPersonalDevice ? "Creando sala..." : "Creando mesa...",
      creatingLobby: true,
    });

    this.tryCreateTableLobby(chosenMode)
      .then(async (response) => {
        if (!response.ok) {
          throw new Error("Server error creating lobby");
        }
        const data = await response.json();
        const lobbyCode: string = data.lobby;
        const tableToken: string = data.tableToken;
        const expiresAt: number = data.expiresAt || Date.now() + 15 * 60 * 1000;
        const serverMode: GameMode =
          data.gameMode === "EPIC" ? "EPIC" : chosenMode;

        if (!lobbyCode || !tableToken) {
          throw new Error("Invalid new-lobby JSON response");
        }

        Cookies.set(COOKIE_LOBBY, lobbyCode);
        this.setState({ lobbyGameMode: serverMode, expiresAt });

        if (isPersonalDevice) {
          this.pendingHostLocalAdd = null;
          Cookies.set(COOKIE_NAME, hostName, { expires: 7 });
          this.openRemoteWebSocket(hostName, lobbyCode, "");
          return;
        }

        if (this.state.hostAlsoPlays && hostName && /^\d{4}$/.test(hostPin)) {
          Cookies.set(COOKIE_NAME, hostName, { expires: 7 });
          this.pendingHostLocalAdd = { name: hostName, pin: hostPin };
        } else {
          this.pendingHostLocalAdd = null;
        }

        this.openTableWebSocket(lobbyCode, tableToken, expiresAt);
      })
      .catch(() => {
        this.setState({
          creatingLobby: false,
          createLobbyError: isPersonalDevice
            ? "No se pudo crear la sala en este momento. Inténtalo de nuevo."
            : "No se pudo crear la mesa en este momento. Inténtalo de nuevo.",
        });
      });
  };

  renderLoginPage() {
    const { homeTab, resumeSession, resumeStatus, createDeviceMode } =
      this.state;
    const isPersonalDevice = createDeviceMode === "remote";
    return (
      <div className="app-shell App">
        {this.renderTopBar()}

        <main className="home-container">
          {resumeSession && resumeStatus && resumeStatus.canResume && (
            <SessionResumeCard
              session={resumeSession}
              status={resumeStatus}
              resuming={this.state.resumingSession}
              onResume={this.handleResumeSession}
              onDiscard={this.handleDiscardSession}
            />
          )}

          <div className="home-card">
            <div className="home-tabs" role="tablist">
              <button
                type="button"
                role="tab"
                aria-selected={homeTab === "create"}
                className={
                  "home-tab" + (homeTab === "create" ? " active" : "")
                }
                onClick={() => this.setState({ homeTab: "create" })}
              >
                Crear sala
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={homeTab === "join"}
                className={"home-tab" + (homeTab === "join" ? " active" : "")}
                onClick={() => this.setState({ homeTab: "join" })}
              >
                Unirse con mi celular
              </button>
            </div>

            {homeTab === "create" ? (
              <div>
                <div className="form-group">
                  <label>Tipo de dispositivo</label>
                  <div
                    className="mode-picker"
                    role="radiogroup"
                    aria-label="Tipo de dispositivo principal"
                  >
                    <button
                      type="button"
                      role="radio"
                      aria-checked={isPersonalDevice}
                      className={
                        "mode-option" + (isPersonalDevice ? " active" : "")
                      }
                      onClick={() =>
                        this.setState({
                          createDeviceMode: "remote",
                          createLobbyError: "",
                        })
                      }
                    >
                      <strong>Jugador individual</strong>
                      <span>
                        Tu celular personal: sin PIN, invita amigos por QR o
                        código.
                      </span>
                    </button>
                    <button
                      type="button"
                      role="radio"
                      aria-checked={!isPersonalDevice}
                      className={
                        "mode-option" + (!isPersonalDevice ? " active" : "")
                      }
                      onClick={() =>
                        this.setState({
                          createDeviceMode: "table",
                          createLobbyError: "",
                        })
                      }
                    >
                      <strong>Tablero compartido</strong>
                      <span>
                        Centro de mesa: cada jugador sin celular usa PIN de 4
                        dígitos.
                      </span>
                    </button>
                  </div>
                </div>

                <div className="form-group">
                  <label>Modo de partida</label>
                  {this.renderModePicker(
                    this.state.selectedGameMode,
                    (mode) => this.setState({ selectedGameMode: mode }),
                    false
                  )}
                </div>

                {isPersonalDevice ? (
                  <>
                    <div className="form-group">
                      <label htmlFor="host-name-input">
                        Tu nombre ({12 - this.state.createLobbyName.length})
                      </label>
                      <input
                        id="host-name-input"
                        type="text"
                        maxLength={12}
                        autoComplete="off"
                        placeholder="Ej. Carlos"
                        value={this.state.createLobbyName}
                        onChange={(e) =>
                          this.setState({
                            createLobbyName: e.target.value
                              .replace(/\s\s+/g, " ")
                              .replace(/^\s+/, "")
                              .slice(0, 12),
                            createLobbyError: "",
                          })
                        }
                        onKeyDown={(e) => {
                          if (
                            e.key === "Enter" &&
                            this.shouldCreateTableButtonBeEnabled()
                          ) {
                            this.onClickCreateTableLobby();
                          }
                        }}
                      />
                    </div>
                    <p style={{ opacity: 0.78, fontSize: "0.88rem" }}>
                      Jugarás directamente desde este dispositivo como anfitrión,{" "}
                      <strong>sin pedirte PIN</strong>. Al entrar podrás
                      compartir el código o QR con tus amigos.
                    </p>
                  </>
                ) : (
                  <>
                    <label className="toggle-row">
                      <input
                        type="checkbox"
                        checked={this.state.hostAlsoPlays}
                        onChange={(e) =>
                          this.setState({
                            hostAlsoPlays: e.target.checked,
                            createLobbyError: "",
                          })
                        }
                      />
                      <span>También juego en este dispositivo</span>
                    </label>

                    {this.state.hostAlsoPlays ? (
                      <>
                        <div className="form-group">
                          <label htmlFor="host-name-input">
                            Tu nombre ({12 - this.state.createLobbyName.length})
                          </label>
                          <input
                            id="host-name-input"
                            type="text"
                            maxLength={12}
                            autoComplete="off"
                            placeholder="Ej. Carlos"
                            value={this.state.createLobbyName}
                            onChange={(e) =>
                              this.setState({
                                createLobbyName: e.target.value
                                  .replace(/\s\s+/g, " ")
                                  .replace(/^\s+/, "")
                                  .slice(0, 12),
                                createLobbyError: "",
                              })
                            }
                          />
                        </div>

                        <div className="form-group">
                          <label htmlFor="host-pin-input">
                            Tu PIN secreto (4 dígitos numéricos)
                          </label>
                          <div className="pin-input-row">
                            <input
                              id="host-pin-input"
                              type={this.state.showHostPin ? "text" : "password"}
                              inputMode="numeric"
                              pattern="[0-9]*"
                              maxLength={4}
                              autoComplete="new-password"
                              placeholder="••••"
                              value={this.state.hostPin}
                              onChange={(e) =>
                                this.setState({
                                  hostPin: e.target.value
                                    .replace(/\D/g, "")
                                    .slice(0, 4),
                                  createLobbyError: "",
                                })
                              }
                              onKeyDown={(e) => {
                                if (
                                  e.key === "Enter" &&
                                  this.shouldCreateTableButtonBeEnabled()
                                ) {
                                  this.onClickCreateTableLobby();
                                }
                              }}
                            />
                            <button
                              type="button"
                              className="btn-ghost"
                              onClick={() =>
                                this.setState((prev) => ({
                                  showHostPin: !prev.showHostPin,
                                }))
                              }
                            >
                              {this.state.showHostPin ? "Ocultar" : "Ver"}
                            </button>
                          </div>
                        </div>
                      </>
                    ) : (
                      <p style={{ opacity: 0.78, fontSize: "0.9rem" }}>
                        Modo tablero público puro: podrás agregar jugadores con
                        PIN o escanear el QR desde los celulares al entrar a la
                        sala.
                      </p>
                    )}
                  </>
                )}

                {this.state.createLobbyError && (
                  <p id="errormessage">{this.state.createLobbyError}</p>
                )}

                <button
                  type="button"
                  className="btn-primary"
                  style={{ width: "100%", marginTop: "8px" }}
                  onClick={this.onClickCreateTableLobby}
                  disabled={!this.shouldCreateTableButtonBeEnabled()}
                >
                  {this.state.creatingLobby
                    ? isPersonalDevice
                      ? "CREANDO SALA..."
                      : "CREANDO MESA..."
                    : isPersonalDevice
                    ? "CREAR SALA"
                    : "CREAR MESA"}
                </button>
              </div>
            ) : (
              <div>
                <p style={{ marginTop: 0, opacity: 0.85, fontSize: "0.94rem" }}>
                  Ingresa el código de 4 letras de la mesa y juega en privado
                  desde tu propio celular.
                </p>

                <div className="form-group">
                  <label htmlFor="join-lobby-input">Código de sala</label>
                  <input
                    id="join-lobby-input"
                    type="text"
                    maxLength={LOBBY_CODE_LENGTH}
                    autoComplete="off"
                    placeholder="ABCD"
                    value={this.state.joinLobby}
                    onChange={(e) =>
                      this.setState({
                        joinLobby: e.target.value
                          .replace(/[^a-zA-Z]/g, "")
                          .toUpperCase()
                          .slice(0, LOBBY_CODE_LENGTH),
                        joinError: "",
                      })
                    }
                  />
                </div>

                <div className="form-group">
                  <label htmlFor="join-name-input">
                    Tu nombre ({12 - this.state.joinName.length})
                  </label>
                  <input
                    id="join-name-input"
                    type="text"
                    maxLength={12}
                    autoComplete="off"
                    placeholder="Ej. María"
                    value={this.state.joinName}
                    onChange={(e) =>
                      this.setState({
                        joinName: e.target.value
                          .replace(/\s\s+/g, " ")
                          .replace(/^\s+/, "")
                          .slice(0, 12),
                        joinError: "",
                      })
                    }
                    onKeyDown={(e) => {
                      if (e.key === "Enter" && this.shouldJoinButtonBeEnabled()) {
                        this.onClickJoin();
                      }
                    }}
                  />
                </div>

                {this.state.joinError && (
                  <p id="errormessage">{this.state.joinError}</p>
                )}

                <button
                  type="button"
                  className="btn-primary"
                  style={{ width: "100%", marginTop: "8px" }}
                  onClick={this.onClickJoin}
                  disabled={!this.shouldJoinButtonBeEnabled()}
                >
                  UNIRSE A LA SALA
                </button>
              </div>
            )}
          </div>

          <LoginPageContent />
        </main>
      </div>
    );
  }

  /////////// Lobby Page

  onClickChangeIcon() {
    this.showChangeIconAlert(this.state.name, false);
  }

  updateChangeIconAlert(targetUser: string, isLocalTableTarget = false) {
    this.setState({
      alertContent: (
        <IconSelection
          onConfirm={() => {
            this.setState({ editingIconForPlayer: "" });
            this.clearAnimationQueue();
            this.hideAlertAndFinish(false);
          }}
          sendWSCommand={this.sendWSCommand}
          playerToIcon={this.state.icons}
          players={this.state.usernames}
          user={targetUser}
          onSelectIcon={
            isLocalTableTarget
              ? (iconId: string) => {
                  this.sendWSCommand({
                    command: WSCommandType.SELECT_LOCAL_ICON,
                    target: targetUser,
                    icon: iconId,
                  });
                }
              : undefined
          }
        />
      ),
    });
  }

  showChangeIconAlert(targetUser: string, isLocalTableTarget = false) {
    this.setState({
      editingIconForPlayer: isLocalTableTarget ? targetUser : "",
    });
    this.queueAlert(<div />, false);
    this.updateChangeIconAlert(targetUser, isLocalTableTarget);
  }

  shouldStartGameBeEnabled() {
    if (this.state.usernames.length < 1) {
      return false;
    }
    for (let i = 0; i < this.state.usernames.length; i++) {
      const icon = this.state.icons[this.state.usernames[i]];
      if (!icon || icon === defaultPortrait) {
        return false;
      }
    }
    return true;
  }

  onClickStartGame() {
    this.sendWSCommand({ command: WSCommandType.START_GAME });
  }

  onClickLeaveLobby() {
    this.reconnectOnConnectionClosed = false;
    clearStoredSession();
    this.websocket?.close();
    this.setState({
      page: PAGE.LOGIN,
      isTableMode: false,
      tableToken: "",
      sessionToken: "",
      resumeSession: null,
      resumeStatus: null,
    });
  }

  onClickCopy() {
    const inviteUrl = window.location.origin + "/?lobby=" + this.state.lobby;
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard
        .writeText(inviteUrl)
        .then(() => this.showSnackBar("¡Enlace copiado!"))
        .catch(() => this.fallbackCopyText());
    } else {
      this.fallbackCopyText();
    }
  }

  fallbackCopyText() {
    const text = document.getElementById("linkText") as HTMLInputElement | null;
    if (!text) return;
    text.select();
    text.setSelectionRange(0, 999999);
    document.execCommand("copy");
    this.showSnackBar("¡Enlace copiado!");
  }

  showSnackBar(message: string) {
    this.setState({ snackbarMessage: message });
    const snackbar = document.getElementById("snackbar");
    if (!snackbar) {
      return;
    }
    snackbar.className = "show";
    this.snackbarMessages++;
    setTimeout(() => {
      this.snackbarMessages--;
      if (this.snackbarMessages === 0 && snackbar) {
        snackbar.className = snackbar.className.replace("show", "");
      }
    }, 3000);
  }

  renderLobbyPage() {
    const {
      isTableMode,
      lobbyGameMode,
      usernames,
      icons,
      localPlayers,
      disconnectedPlayers,
      lobby,
      name,
    } = this.state;

    const isVIP =
      isTableMode || (usernames.length > 0 && usernames[0] === name);
    const inviteUrl = window.location.origin + "/?lobby=" + lobby;
    const botsNeeded = Math.max(0, 5 - usernames.length);

    return (
      <div className="app-shell App">
        {this.renderTopBar()}

        <CustomAlert show={this.state.showAlert}>
          {this.state.alertContent}
        </CustomAlert>

        <LocalPlayerSetupModal
          open={this.state.showAddLocalModal}
          existingNames={usernames}
          playerToIcon={icons}
          onAddPlayer={(playerName, pin, icon, keepOpen) => {
            this.sendWSCommand({
              command: WSCommandType.ADD_LOCAL_PLAYER,
              target: playerName,
              pin,
              icon,
            });
            if (!keepOpen) {
              this.setState({ showAddLocalModal: false });
            } else {
              this.showSnackBar(`Jugador "${playerName}" agregado.`);
            }
          }}
          onClose={() => this.setState({ showAddLocalModal: false })}
        />

        <main className="lobby-container">
          <div className="lobby-grid">
            {/* Left: Invite card + QR */}
            <section className="lobby-invite-card">
              <div style={{ fontSize: "0.82rem", letterSpacing: "0.1em", opacity: 0.75 }}>
                CÓDIGO DE SALA
              </div>
              <div className="lobby-code-big">{lobby}</div>
              <QrCodeSvg value={inviteUrl} size={172} />
              <p style={{ margin: "10px 0 8px", fontSize: "0.88rem", opacity: 0.82 }}>
                {isTableMode
                  ? "Escanea con tu celular o comparte el enlace para jugar en modo mixto."
                  : "Comparte el código, enlace o QR para invitar a tus amigos desde sus celulares."}
              </p>
              <div className="invite-link-row">
                <input
                  id="linkText"
                  type="text"
                  readOnly
                  value={inviteUrl}
                  aria-label="Enlace de invitación"
                />
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={this.onClickCopy}
                >
                  Copiar enlace
                </button>
              </div>
            </section>

            {/* Right: Mode picker + Players list + table controls */}
            <section className="lobby-players-card">
              <div className="form-group" style={{ marginBottom: "8px" }}>
                <label>
                  Modo de partida {isVIP ? "(toca para cambiar)" : ""}
                </label>
                {this.renderModePicker(
                  lobbyGameMode,
                  (mode) => {
                    this.setState({ lobbyGameMode: mode });
                    this.sendWSCommand({
                      command: WSCommandType.SET_GAME_MODE,
                      mode,
                    });
                  },
                  !isVIP
                )}
              </div>

              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  flexWrap: "wrap",
                  gap: "10px",
                  marginBottom: "10px",
                }}
              >
                <h2 style={{ margin: 0 }}>
                  Jugadores ({usernames.length}/{MAX_PLAYERS})
                </h2>

                {isTableMode ? (
                  <button
                    type="button"
                    className="btn-primary"
                    disabled={usernames.length >= MAX_PLAYERS}
                    onClick={() => this.setState({ showAddLocalModal: true })}
                  >
                    + Agregar jugador en esta mesa
                  </button>
                ) : (
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={this.onClickChangeIcon}
                  >
                    Cambiar retrato
                  </button>
                )}
              </div>

              {usernames.length === 0 ? (
                <div className="guide-example-box">
                  Aún no hay jugadores en la sala. Agrega al menos un jugador en
                  esta mesa o espera a que alguien escanee el QR desde su
                  celular.
                </div>
              ) : (
                <div className="player-badge-row">
                  {usernames.map((playerName, idx) => {
                    const iconKey = icons[playerName] || defaultPortrait;
                    const isLocal = localPlayers.includes(playerName);
                    const isOffline = disconnectedPlayers.includes(playerName);
                    const isHost = idx === 0;
                    const needsIcon = iconKey === defaultPortrait;

                    return (
                      <div key={playerName} className="player-chip">
                        <img
                          src={portraits[iconKey] || portraits[defaultPortrait]}
                          alt={playerName}
                          style={{
                            width: "36px",
                            height: "36px",
                            borderRadius: "50%",
                            objectFit: "cover",
                          }}
                        />
                        <div style={{ flex: 1, minWidth: 0, textAlign: "left" }}>
                          <div
                            style={{
                              fontWeight: 700,
                              whiteSpace: "nowrap",
                              overflow: "hidden",
                              textOverflow: "ellipsis",
                            }}
                          >
                            {playerName}
                            {!isTableMode && playerName === name
                              ? " (tú)"
                              : ""}
                          </div>
                          <div
                            style={{
                              display: "flex",
                              flexWrap: "wrap",
                              gap: "4px",
                              marginTop: "3px",
                            }}
                          >
                            {isHost && (
                              <span className="badge-host">Anfitrión</span>
                            )}
                            {isLocal ? (
                              <span className="badge-local">En mesa</span>
                            ) : (
                              <span className="badge-remote">En celular</span>
                            )}
                            {isOffline && (
                              <span className="badge-offline">Desconectado</span>
                            )}
                            {needsIcon && (
                              <span className="badge-offline">
                                Eligiendo retrato...
                              </span>
                            )}
                          </div>
                        </div>

                        {(isTableMode || (isVIP && playerName !== name)) && (
                          <div style={{ display: "flex", gap: "6px" }}>
                            {isTableMode && isLocal ? (
                              <>
                                <button
                                  type="button"
                                  className="btn-ghost"
                                  onClick={() =>
                                    this.showChangeIconAlert(playerName, true)
                                  }
                                >
                                  Retrato
                                </button>
                                <button
                                  type="button"
                                  className="btn-danger"
                                  onClick={() =>
                                    this.sendWSCommand({
                                      command:
                                        WSCommandType.REMOVE_LOCAL_PLAYER,
                                      target: playerName,
                                    })
                                  }
                                >
                                  Quitar
                                </button>
                              </>
                            ) : (
                              <button
                                type="button"
                                className="btn-danger"
                                onClick={() =>
                                  this.sendWSCommand({
                                    command: WSCommandType.KICK_PLAYER,
                                    target: playerName,
                                  })
                                }
                              >
                                Expulsar
                              </button>
                            )}
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              )}

              {usernames.length > 0 && botsNeeded > 0 && (
                <p
                  style={{
                    marginTop: "12px",
                    marginBottom: 0,
                    fontSize: "0.86rem",
                    opacity: 0.78,
                  }}
                >
                  Puedes iniciar desde 1 jugador: los {botsNeeded} espacios
                  faltantes hasta 5 se completarán automáticamente con bots
                  históricos de Latinoamérica (Bolívar, Juárez, San Martín,
                  Martí...).
                </p>
              )}

              <div className="lobby-actions-bar">
                {!isVIP && (
                  <span style={{ fontSize: "0.88rem", opacity: 0.8 }}>
                    Esperando a que el anfitrión inicie la partida...
                  </span>
                )}
                <button
                  type="button"
                  className="btn-primary"
                  onClick={this.onClickStartGame}
                  disabled={!isVIP || !this.shouldStartGameBeEnabled()}
                >
                  INICIAR PARTIDA
                </button>
                <button
                  type="button"
                  className="btn-ghost"
                  onClick={this.onClickLeaveLobby}
                >
                  Salir de la sala
                </button>
              </div>
            </section>
          </div>
        </main>

        <div style={{ textAlign: "center" }}>
          <div id="snackbar">{this.state.snackbarMessage}</div>
        </div>
      </div>
    );
  }

  /////////// Game Page & State Transitions

  showExecutionResults(name: string, newState: GameState): void {
    if (newState.lastExecutionBlocked) {
      const isTarget = Boolean(name && name === newState.targetUser);
      this.queueAlert(
        <ButtonPrompt
          label={"🛡️ EJECUCIÓN BLOQUEADA POR ESCUDO"}
          footerText={
            isTarget
              ? "¡Sobreviviste! Tu Escudo Constitucional bloqueó el disparo y el escudo se ha consumido."
              : `${newState.targetUser} estaba protegido por el Escudo Constitucional: sobrevivió al disparo y el escudo se ha consumido.`
          }
          buttonOnClick={this.hideAlertAndFinish}
          buttonText={"ENTENDIDO"}
        >
          <PlayerDisplay
            user={name}
            gameState={newState}
            showRoles={false}
            showLabels={false}
            playerDisabledFilter={DISABLE_NONE}
            players={[newState.targetUser!]}
          />
        </ButtonPrompt>,
        false
      );
      return;
    }

    if (name && name === newState.targetUser) {
      this.queueAlert(
        <ButtonPrompt
          label={"HAS SIDO EJECUTADO"}
          headerText={
            "Los jugadores ejecutados no pueden hablar, votar ni postularse para un cargo. No debes revelar tu identidad al grupo."
          }
          buttonOnClick={this.hideAlertAndFinish}
        />,
        false
      );
    } else {
      this.queueAlert(
        <ButtonPrompt
          label={"RESULTADOS DE LA EJECUCIÓN"}
          footerText={
            newState.targetUser +
            " ha sido ejecutado. Ya no puede hablar, votar ni postularse para un cargo."
          }
          buttonOnClick={this.hideAlertAndFinish}
          buttonText={"ENTENDIDO"}
        >
          <PlayerDisplay
            user={name}
            gameState={newState}
            showRoles={false}
            playerDisabledFilter={DISABLE_EXECUTED_PLAYERS}
            players={[newState.targetUser!]}
          />
        </ButtonPrompt>,
        false
      );
    }
  }

  onGameStateChanged(newState: GameState) {
    const oldState = this.state.gameState;
    const isTable = Boolean(newState.isTableView || this.state.isTableMode);
    const name = isTable ? "" : this.state.name;
    const isPresident = !isTable && name === newState.president;
    const isChancellor = !isTable && name === newState.chancellor;
    const state = newState.state;

    const isInitialHydration =
      oldState.hasOwnProperty(PARAM_STATE) &&
      oldState[PARAM_STATE] === STATE_SETUP;

    if (isInitialHydration) {
      this.setState({
        liberalPolicies: newState.liberalPolicies,
        fascistPolicies: newState.fascistPolicies,
        electionTracker: newState.electionTracker,
        drawDeckSize: newState.drawSize,
        discardDeckSize: newState.discardSize,
      });
    }

    const statesToShowPolicyFor = [
      LobbyState.POST_LEGISLATIVE,
      LobbyState.PP_INVESTIGATE,
      LobbyState.PP_EXECUTION,
      LobbyState.PP_ELECTION,
      LobbyState.PP_PEEK,
      LobbyState.PP_BAN_CHANCELLOR,
      LobbyState.PP_BLUE_AUDIT,
      LobbyState.PP_BLUE_IMMUNITY,
      LobbyState.INFILTRATOR_OATH,
      LobbyState.FASCIST_VICTORY_POLICY,
      LobbyState.LIBERAL_VICTORY_POLICY,
    ];
    if (!isInitialHydration && statesToShowPolicyFor.includes(state)) {
      if (newState.electionTracker !== this.state.gameState.electionTracker) {
        const newPos = newState.electionTracker;
        const advancedToThree =
          newPos === 0 && newState.electionTrackerAdvanced;
        if (newPos !== 0 || advancedToThree) {
          if (oldState[PARAM_STATE] === STATE_CHANCELLOR_VOTING) {
            this.addAnimationToQueue(() => this.showVotes(newState));
          }
          const trackerPosition = advancedToThree ? 3 : newPos;
          this.queueAlert(
            <ElectionTrackerAlert
              trackerPosition={trackerPosition}
              closeAlert={this.hideAlertAndFinish}
            />,
            false
          );
        }
      }

      const liberalChanged =
        newState.liberalPolicies !== oldState.liberalPolicies;
      const fascistChanged =
        newState.fascistPolicies !== oldState.fascistPolicies;

      if (liberalChanged || fascistChanged) {
        const latestRec =
          newState.roundHistory && newState.roundHistory.length > 0
            ? newState.roundHistory[newState.roundHistory.length - 1]
            : undefined;
        const byChaos = Boolean(
          (latestRec && latestRec.byChaos) ||
            (newState.electionTracker === 0 &&
              newState.electionTrackerAdvanced)
        );
        this.queueAlert(
          <PolicyEnactedAlert
            hideAlert={this.hideAlertAndFinish}
            policyType={newState.lastPolicy}
            policyCard={newState.lastPolicyCard || null}
            byChaos={byChaos}
          />,
          false
        );
      }

      this.addAnimationToQueue(() => {
        this.setState({
          liberalPolicies: newState.liberalPolicies,
          fascistPolicies: newState.fascistPolicies,
          electionTracker: newState.electionTracker,
        });
        setTimeout(() => this.onAnimationFinish(), 500);
      });
    }

    if (newState[PARAM_STATE] !== this.state.gameState[PARAM_STATE]) {
      if (
        newState.lastState === LobbyState.INFILTRATOR_OATH &&
        newState.revealedInfiltratorName &&
        !isInitialHydration
      ) {
        const isBlue = newState.revealedInfiltratorAlliance === Role.LIBERAL;
        const bonusText = isBlue
          ? "Recibe 🛡️ Escudo Constitucional automático para protegerlo de la próxima ejecución."
          : "Para equilibrar la balanza: entran +2 leyes Azules al mazo y los Demócratas ganan 1 🛡️ Salvaguarda contra el Caos.";
        this.queueAlert(
          <ButtonPrompt
            label={
              isBlue
                ? "🕊️ INFILTRADO REVELADO · DEMÓCRATA"
                : "☠️ INFILTRADO REVELADO · AUTORITARIO"
            }
            footerText={`${newState.revealedInfiltratorName} era El Infiltrado y juró lealtad a los ${
              isBlue ? "DEMÓCRATAS" : "AUTORITARIOS"
            }. ${bonusText}`}
            buttonText={"ENTENDIDO"}
            buttonOnClick={this.hideAlertAndFinish}
          >
            <PlayerDisplay
              user={name}
              gameState={newState}
              showLabels={false}
              players={[newState.revealedInfiltratorName]}
            />
          </ButtonPrompt>,
          false
        );
      }

      switch (newState[PARAM_STATE]) {
        case STATE_CHANCELLOR_NOMINATION:
          if (
            !isTable &&
            newState.electionTracker === 0 &&
            newState.liberalPolicies === 0 &&
            newState.fascistPolicies === 0 &&
            newState.players[name]
          ) {
            this.queueAlert(
              <RoleAlert
                role={newState.players[name].id}
                gameState={newState}
                name={name}
                dictatorName={newState.dictatorName}
                onClick={() => {
                  this.hideAlertAndFinish();
                }}
              />,
              false
            );
          }

          this.queueEventUpdate("NOMINACIÓN DE CANCILLER");
          if (
            isTable &&
            newState.unseenRolePlayers &&
            newState.unseenRolePlayers.length > 0
          ) {
            this.queueStatusMessage(
              "Cada jugador en la mesa debe consultar su rol secreto con su PIN."
            );
          } else {
            this.queueStatusMessage(
              `Esperando a que ${newState.president} nomine a un Canciller.`
            );
          }

          if (isPresident) {
            this.queueAlert(
              SelectNominationPrompt(name, newState, this.sendWSCommand)
            );
          }
          break;

        case STATE_CHANCELLOR_VOTING:
          this.setState({ statusBarText: "" });
          this.queueEventUpdate("VOTACIÓN");
          this.queueStatusMessage(
            `Votando gobierno: ${newState.president} (Pres.) y ${newState.chancellor} (Canc.).`
          );
          if (
            !isTable &&
            newState.players[name] &&
            newState.players[name][PLAYER_IS_ALIVE] &&
            !Object.keys(newState.userVotes).includes(name)
          ) {
            this.queueAlert(
              <VotingPrompt
                gameState={newState}
                sendWSCommand={this.sendWSCommand}
                user={name}
              />,
              true
            );
          }
          break;

        case STATE_LEGISLATIVE_PRESIDENT:
          if (!isInitialHydration) {
            this.addAnimationToQueue(() => this.showVotes(newState));
          }
          this.queueEventUpdate("SESIÓN LEGISLATIVA");
          this.queueStatusMessage(
            newState.activeCrisis === "EMERGENCY_DRAW"
              ? `⚡ Debate de Emergencia: ${newState.president} descarta 2 de 4 leyes.`
              : `Esperando a que ${newState.president} descarte una ley.`
          );

          if (isPresident && newState.presidentChoices) {
            this.queueAlert(
              <PresidentLegislativePrompt
                policyOptions={newState.presidentChoices}
                policyCards={newState.presidentChoiceCards}
                discardsRemaining={newState.presidentDiscardsRemaining}
                activeCrisis={newState.activeCrisis}
                sendWSCommand={this.sendWSCommand}
              />
            );
          }
          break;

        case STATE_LEGISLATIVE_CHANCELLOR: {
          const vetoThreshold =
            typeof newState.vetoUnlockThreshold === "number"
              ? newState.vetoUnlockThreshold
              : newState.gameMode === "EPIC"
              ? 6
              : 5;
          const canVeto =
            typeof newState.canVeto === "boolean"
              ? newState.canVeto
              : newState.fascistPolicies >= vetoThreshold &&
                !newState.vetoOccurred;

          this.queueStatusMessage(
            `Esperando a que ${newState.chancellor} promulgue una ley.`
          );
          if (isChancellor && newState.chancellorChoices) {
            this.queueAlert(
              <ChancellorLegislativePrompt
                fascistPolicies={newState.fascistPolicies}
                vetoUnlockThreshold={vetoThreshold}
                showError={(message: string) => this.showSnackBar(message)}
                policyOptions={newState.chancellorChoices}
                policyCards={newState.chancellorChoiceCards}
                sendWSCommand={this.sendWSCommand}
                enableVeto={canVeto}
              />
            );
          }
          break;
        }

        case STATE_LEGISLATIVE_PRESIDENT_VETO:
          this.queueStatusMessage(
            `${newState.chancellor} solicitó veto. Esperando la decisión de ${newState.president}.`
          );
          if (isPresident) {
            this.queueAlert(
              <VetoPrompt
                sendWSCommand={this.sendWSCommand}
                electionTracker={newState.electionTracker}
              />,
              true
            );
          }
          break;

        case STATE_PP_PEEK:
          this.queueEventUpdate("PODER PRESIDENCIAL");
          if (isPresident && newState.peek) {
            this.queueAlert(
              <PeekPrompt
                policies={newState.peek}
                policyCards={newState.peekCards}
                sendWSCommand={this.sendWSCommand}
              />,
              true
            );
          } else {
            this.queueStatusMessage(
              `Espiar: ${newState.president} está viendo las próximas 3 leyes.`
            );
          }
          break;

        case STATE_PP_ELECTION:
          this.queueEventUpdate("PODER PRESIDENCIAL");
          if (isPresident) {
            this.queueAlert(
              SelectSpecialElectionPrompt(name, newState, this.sendWSCommand)
            );
          } else {
            this.queueStatusMessage(
              `Elección especial: ${newState.president} está eligiendo al próximo Presidente.`
            );
          }
          break;

        case STATE_PP_BAN_CHANCELLOR:
          this.queueEventUpdate("INHABILITAR CANCILLER");
          if (isPresident) {
            this.queueAlert(
              SelectBanChancellorPrompt(name, newState, this.sendWSCommand)
            );
          } else {
            this.queueStatusMessage(
              `Inhabilitar Canciller: ${newState.president} elige a quién bloquear la próxima ronda.`
            );
          }
          break;

        case STATE_PP_BLUE_AUDIT:
          this.queueEventUpdate("PODER AZUL · AUDITORÍA");
          if (isPresident && newState.auditCards) {
            this.queueAlert(
              <BlueAuditPrompt
                auditCards={newState.auditCards}
                sendWSCommand={this.sendWSCommand}
              />,
              true
            );
          } else {
            this.queueStatusMessage(
              `Auditoría Pública: ${newState.president} revisa las próximas 2 leyes del mazo.`
            );
          }
          break;

        case STATE_PP_BLUE_IMMUNITY:
          this.queueEventUpdate("PODER AZUL · ESCUDO");
          if (isPresident) {
            this.queueAlert(
              SelectBlueImmunityPrompt(name, newState, this.sendWSCommand)
            );
          } else {
            this.queueStatusMessage(
              `Escudo Constitucional: ${newState.president} elige a quién proteger contra ejecuciones.`
            );
          }
          break;

        case STATE_PP_EXECUTION:
          this.queueEventUpdate("PODER PRESIDENCIAL");
          if (isPresident) {
            this.queueAlert(
              SelectExecutionPrompt(name, newState, this.sendWSCommand),
              true
            );
          } else {
            this.queueStatusMessage(
              `Ejecución: ${newState.president} está eligiendo a un jugador para ejecutar.`
            );
          }
          break;

        case STATE_PP_INVESTIGATE:
          this.queueEventUpdate("PODER PRESIDENCIAL");
          if (isPresident) {
            this.queueAlert(
              SelectInvestigationPrompt(name, newState, this.sendWSCommand)
            );
          } else {
            this.queueStatusMessage(
              `Investigación: ${newState.president} está eligiendo a un jugador para investigar.`
            );
          }
          break;

        case LobbyState.INFILTRATOR_OATH: {
          this.queueEventUpdate("DESTAPE DE INFILTRADO");
          if (isTable) {
            this.queueStatusMessage(
              "🗝️ El Infiltrado debe destaparse: pulsa «🗝️ Destape de Infiltrado» e ingresa tu PIN."
            );
          } else {
            this.queueStatusMessage(
              "🗝️ El Infiltrado debe elegir su bando para continuar..."
            );
          }
          break;
        }

        case STATE_POST_LEGISLATIVE:
          switch (newState.lastState) {
            case STATE_PP_ELECTION:
              if (!isPresident && !isInitialHydration) {
                this.queueAlert(
                  <ButtonPrompt
                    label={"ELECCIÓN ESPECIAL"}
                    footerText={
                      newState[PARAM_PRESIDENT] +
                      " ha elegido a " +
                      newState.targetUser +
                      " como el próximo presidente." +
                      "\nEl orden presidencial normal se reanudará después de la siguiente ronda."
                    }
                    buttonText={"ENTENDIDO"}
                    buttonOnClick={this.hideAlertAndFinish}
                  >
                    <PlayerDisplay
                      user={name}
                      gameState={newState}
                      showLabels={false}
                      players={[newState.targetUser!]}
                    />
                  </ButtonPrompt>,
                  false
                );
              }
              break;
            case STATE_PP_EXECUTION:
              if (!isInitialHydration) {
                this.showExecutionResults(name, newState);
              }
              break;
            case STATE_PP_BAN_CHANCELLOR:
              if (!isInitialHydration && newState.targetUser) {
                this.queueAlert(
                  <ButtonPrompt
                    label={"🚫 CANCILLER INHABILITADO"}
                    footerText={`${newState.president} inhabilitó a ${newState.targetUser}: no podrá ser nominado como Canciller en la próxima ronda.`}
                    buttonText={"ENTENDIDO"}
                    buttonOnClick={this.hideAlertAndFinish}
                  >
                    <PlayerDisplay
                      user={name}
                      gameState={newState}
                      showLabels={false}
                      players={[newState.targetUser]}
                    />
                  </ButtonPrompt>,
                  false
                );
              }
              break;
            case STATE_PP_BLUE_IMMUNITY:
              if (!isInitialHydration && newState.targetUser) {
                this.queueAlert(
                  <ButtonPrompt
                    label={"🛡️ ESCUDO CONSTITUCIONAL"}
                    footerText={`${newState.president} otorgó el Escudo Constitucional a ${newState.targetUser}: sobrevivirá al próximo intento de ejecución.`}
                    buttonText={"ENTENDIDO"}
                    buttonOnClick={this.hideAlertAndFinish}
                  >
                    <PlayerDisplay
                      user={name}
                      gameState={newState}
                      showLabels={false}
                      players={[newState.targetUser]}
                    />
                  </ButtonPrompt>,
                  false
                );
              }
              break;
            case STATE_PP_INVESTIGATE:
              if (!isPresident && !isTable && !isInitialHydration) {
                const isTarget = newState.targetUser === name;
                const footerText = isTarget
                  ? `Has sido investigado por ${newState[PARAM_PRESIDENT]}. El presidente ahora conoce tu afiliación.`
                  : `${newState.targetUser} ha sido investigado por ${newState[PARAM_PRESIDENT]}. El presidente ahora conoce su afiliación.`;
                this.queueAlert(
                  <ButtonPrompt
                    label={"RESULTADOS DE LA INVESTIGACIÓN"}
                    footerText={footerText}
                    buttonOnClick={this.hideAlertAndFinish}
                    buttonText={"ENTENDIDO"}
                  >
                    <PlayerDisplay
                      user={name}
                      gameState={newState}
                      showLabels={false}
                      players={[newState.targetUser!]}
                    />
                  </ButtonPrompt>,
                  false
                );
              }
              break;
            case STATE_PP_BLUE_AUDIT:
            case STATE_PP_PEEK:
            default:
          }

          this.queueStatusMessage(
            newState.lastState === STATE_PP_INVESTIGATE && isTable
              ? `${newState.targetUser} fue investigado por ${newState.president}. Esperando fin de mandato.`
              : newState.lastState === STATE_PP_BLUE_AUDIT
              ? `${newState.president} completó la Auditoría Pública. Esperando fin de mandato.`
              : `Esperando a que ${newState.president} termine su mandato.`
          );
          break;

        case STATE_LIBERAL_VICTORY_EXECUTION:
        case STATE_FASCIST_VICTORY_ELECTION:
        case STATE_FASCIST_VICTORY_POLICY:
        case STATE_LIBERAL_VICTORY_POLICY: {
          if (
            !isInitialHydration &&
            newState.state === STATE_LIBERAL_VICTORY_EXECUTION
          ) {
            this.showExecutionResults(name, newState);
          }
          if (
            !isInitialHydration &&
            newState.state === STATE_FASCIST_VICTORY_ELECTION
          ) {
            this.addAnimationToQueue(() => this.showVotes(newState));
          }

          const fascistPlayers: string[] = [];
          const liberalPlayers: string[] = [];
          newState.playerOrder.forEach((player) => {
            const role = newState.players[player]?.id;
            if (role === Role.FASCIST || role === Role.HITLER) {
              fascistPlayers.push(player);
            } else {
              liberalPlayers.push(player);
            }
          });

          let victoryMessage = "";
          let messageClass = "highlight";
          let headerImage = VictoryFascistHeader;
          let headerAlt = "";
          let players: string[] = [];
          const st = newState.state;
          const fascistVictoryPolicy = st === STATE_FASCIST_VICTORY_POLICY;
          const fascistVictoryElection = st === STATE_FASCIST_VICTORY_ELECTION;
          const liberalVictoryPolicy = st === STATE_LIBERAL_VICTORY_POLICY;
          const liberalVictoryExecution =
            st === STATE_LIBERAL_VICTORY_EXECUTION;

          const dictatorName = getMatchDictator(
            newState.playerOrder,
            newState.dictatorName
          );
          const fasGoal =
            newState.fascistPoliciesToWin ||
            (newState.gameMode === "EPIC" ? 8 : 6);
          const libGoal =
            newState.liberalPoliciesToWin ||
            (newState.gameMode === "EPIC" ? 7 : 5);

          if (fascistVictoryElection || fascistVictoryPolicy) {
            players = fascistPlayers.concat(liberalPlayers);
            headerImage = VictoryFascistHeader;
            headerAlt = "Victoria de los Autoritarios, con ícono de calavera.";
            messageClass = "highlight";
            if (fascistVictoryPolicy) {
              victoryMessage = `¡Los autoritarios promulgaron ${fasGoal} leyes!`;
            } else if (fascistVictoryElection) {
              victoryMessage = `¡Los autoritarios eligieron a ${dictatorName} como canciller!`;
            }
          } else {
            players = liberalPlayers.concat(fascistPlayers);
            headerImage = VictoryLiberalHeader;
            headerAlt = "Victoria de los Demócratas, con ícono de paloma.";
            messageClass = "highlight-blue";
            if (liberalVictoryPolicy) {
              victoryMessage = `¡Los demócratas promulgaron ${libGoal} leyes!`;
            } else if (liberalVictoryExecution) {
              victoryMessage = `¡Los demócratas ejecutaron a ${dictatorName}!`;
            }
          }

          this.addAnimationToQueue(() => {
            this.setState({
              alertContent: (
                <ButtonPrompt
                  renderLabel={() => (
                    <>
                      <img
                        src={headerImage}
                        alt={headerAlt}
                        id={"victory-header"}
                      />
                      <p
                        style={{ textAlign: "center" }}
                        className={messageClass}
                      >
                        {victoryMessage}
                      </p>
                    </>
                  )}
                  buttonText={"VOLVER A LA SALA"}
                  buttonOnClick={() => {
                    this.gameOver = false;
                    this.reconnectOnConnectionClosed = true;
                    this.clearAnimationQueue();
                    this.hideAlertAndFinish(false);
                    this.setState({
                      page: PAGE.LOBBY,
                      gameState: DEFAULT_GAME_STATE,
                      liberalPolicies: 0,
                      fascistPolicies: 0,
                      electionTracker: 0,
                      drawDeckSize: 17,
                      discardDeckSize: 0,
                      showActaModal: false,
                      viewingDecree: null,
                      showCrisisModal: false,
                    });
                    if (this.state.isTableMode) {
                      this.openTableWebSocket(
                        this.state.lobby,
                        this.state.tableToken,
                        this.state.expiresAt
                      );
                    } else {
                      this.openRemoteWebSocket(
                        this.state.name,
                        this.state.lobby,
                        this.state.sessionToken
                      );
                    }
                  }}
                >
                  <PlayerDisplay
                    players={players}
                    playerDisabledFilter={DISABLE_NONE}
                    showRoles={true}
                    showLabels={false}
                    useAsButtons={false}
                    user={name}
                    gameState={newState}
                  />
                </ButtonPrompt>
              ),
              showAlert: true,
            });
          });
          this.gameOver = true;
          this.reconnectOnConnectionClosed = false;
          this.websocket?.close();
          break;
        }

        default:
          break;
      }
    } else if (
      isPresident &&
      newState.state === STATE_LEGISLATIVE_PRESIDENT &&
      newState.presidentChoices &&
      newState.presidentChoices.length > 0 &&
      (oldState.presidentChoices?.length || 0) !==
        newState.presidentChoices.length
    ) {
      // Second discard in EMERGENCY_DRAW (4 -> 3 cards) for remote President
      this.queueAlert(
        <PresidentLegislativePrompt
          policyOptions={newState.presidentChoices}
          policyCards={newState.presidentChoiceCards}
          discardsRemaining={newState.presidentDiscardsRemaining}
          activeCrisis={newState.activeCrisis}
          sendWSCommand={this.sendWSCommand}
        />
      );
    } else if (
      isTable &&
      newState.state === STATE_CHANCELLOR_NOMINATION &&
      oldState.unseenRolePlayers &&
      oldState.unseenRolePlayers.length > 0 &&
      (!newState.unseenRolePlayers || newState.unseenRolePlayers.length === 0)
    ) {
      this.queueStatusMessage(
        `Esperando a que ${newState.president} nomine a un Canciller.`
      );
    }

    this.addAnimationToQueue(() => {
      this.setState({
        drawDeckSize: newState.drawSize,
        discardDeckSize: newState.discardSize,
      });
      this.onAnimationFinish();
    });
  }

  //// Animation Queue

  onAnimationFinish() {
    if (this.animationQueue.length > 0) {
      const func = this.animationQueue.shift();
      if (func !== undefined) {
        func();
      }
    } else {
      this.allAnimationsFinished = true;
      this.setState({ allAnimationsFinished: true });
    }
  }

  clearAnimationQueue() {
    this.allAnimationsFinished = true;
    this.setState({ allAnimationsFinished: true });
    this.animationQueue = [];
  }

  addAnimationToQueue(func: () => void) {
    this.animationQueue.push(func);
    if (this.allAnimationsFinished) {
      this.allAnimationsFinished = false;
      this.setState({ allAnimationsFinished: false });
      const next = this.animationQueue.shift();
      if (next !== undefined) {
        next();
      }
    }
  }

  showVotes(newState: GameState) {
    const isSecret = Boolean(newState.lastVoteSecret);
    this.setState({ statusBarText: isSecret ? "🔒 Abriendo urna blindada..." : "Contando votos..." });

    if (!isSecret) {
      setTimeout(() => {
        this.setState({ showVotes: true });
      }, 1000);
    }

    let noVotes = 0;
    let yesVotes = 0;
    if (isSecret && newState.hasLastVoteTally) {
      yesVotes = newState.lastVoteYesCount ?? 0;
      noVotes = newState.lastVoteNoCount ?? 0;
    } else {
      Object.values(newState.userVotes || {}).forEach((value) => {
        if (value) {
          yesVotes++;
        } else {
          noVotes++;
        }
      });
    }

    setTimeout(() => {
      const prefix = isSecret ? "🔒 " : "";
      if (yesVotes > noVotes) {
        this.setState({
          statusBarText: `${prefix}${yesVotes} SÍ — ${noVotes} NO: Votación aprobada`,
        });
      } else {
        const safeguardNote = newState.lastVoteSafeguarded
          ? " · 🛡️ Salvaguarda (no avanza el Caos)"
          : "";
        this.setState({
          statusBarText: `${prefix}${yesVotes} SÍ — ${noVotes} NO: Votación rechazada${safeguardNote}`,
        });
      }
    }, isSecret ? 900 : 2000);
    setTimeout(
      () => this.setState({ showVotes: false, statusBarText: "" }),
      isSecret ? 4800 : 6000
    );
    setTimeout(() => {
      this.onAnimationFinish();
    }, isSecret ? 5200 : 6500);
  }

  addServerOKListener(func: () => void) {
    this.okMessageListeners.push(func);
  }

  hideAlertAndFinish(delayExit = true) {
    this.setState({ showAlert: false });
    if (delayExit) {
      setTimeout(() => {
        this.setState({ alertContent: <div /> });
        this.onAnimationFinish();
      }, CUSTOM_ALERT_FADE_DURATION);
    } else {
      this.setState({ alertContent: <div /> });
      this.onAnimationFinish();
    }
  }

  queueEventUpdate(message: string, duration = 2000) {
    this.addAnimationToQueue(() => {
      this.setState({
        showEventBar: true,
        eventBarMessage: message,
      });
      setTimeout(() => {
        this.setState({ showEventBar: false });
      }, duration);
      setTimeout(() => {
        this.onAnimationFinish();
      }, duration + EVENT_BAR_FADE_OUT_DURATION);
    });
  }

  queueAlert(content: JSX.Element, closeOnOK = true) {
    this.addAnimationToQueue(() => {
      this.setState({
        alertContent: content,
        showAlert: true,
      });
      if (closeOnOK) {
        this.addServerOKListener(() => this.hideAlertAndFinish(false));
      }
    });
  }

  queueStatusMessage(message: string) {
    this.addAnimationToQueue(() => {
      this.setState({ statusBarText: message });
      this.onAnimationFinish();
    });
  }

  renderCrisisModal() {
    const { showCrisisModal, gameState } = this.state;
    const crisisMeta = getCrisisMeta(gameState.activeCrisis);
    if (!showCrisisModal || !crisisMeta) {
      return null;
    }
    const leaked =
      gameState.activeCrisis === "PRESS_LEAK" ? gameState.leakedTopPolicy : null;

    return (
      <div
        className="privacy-curtain"
        role="dialog"
        aria-modal="true"
        aria-label={crisisMeta.shortLabel}
        onClick={(e) => {
          if (e.target === e.currentTarget) {
            this.setState({ showCrisisModal: false });
          }
        }}
      >
        <div className="decree-viewer-modal">
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              gap: "10px",
            }}
          >
            <span className="crisis-pill">
              {crisisMeta.icon} {crisisMeta.shortLabel}
            </span>
            <button
              type="button"
              className="btn-ghost"
              onClick={() => this.setState({ showCrisisModal: false })}
              aria-label="Cerrar crisis"
            >
              ✕
            </button>
          </div>
          <h3 style={{ margin: "4px 0" }}>{crisisMeta.name}</h3>
          <p style={{ opacity: 0.88, fontSize: "0.9rem", lineHeight: 1.5 }}>
            {crisisMeta.description}
          </p>

          {leaked && (
            <div
              className={
                "law-card " + (leaked.type === LIBERAL ? "liberal" : "fascist")
              }
              style={{ maxWidth: "100%" }}
            >
              <div className="law-card-badge">
                CIMA DEL MAZO ·{" "}
                {leaked.type === LIBERAL
                  ? "🕊️ LEY DEMOCRÁTICA"
                  : "☠️ LEY AUTORITARIA"}
              </div>
              <div className="law-card-title">{leaked.title}</div>
              {leaked.description && (
                <p className="law-decree-text">{leaked.description}</p>
              )}
            </div>
          )}

          <button
            type="button"
            className="btn-primary"
            style={{ width: "100%" }}
            onClick={() => this.setState({ showCrisisModal: false })}
          >
            Entendido
          </button>
        </div>
      </div>
    );
  }

  renderGamePage() {
    const { isTableMode, gameState, localPlayers } = this.state;
    const isTableView = Boolean(isTableMode || gameState.isTableView);
    const pendingLocalActions = gameState.pendingLocalActions || {};
    const gameFinished = isVictoryState(gameState.state);
    const activeMode: GameMode = gameState.gameMode || this.state.lobbyGameMode;
    const crisisMeta = getCrisisMeta(gameState.activeCrisis);
    const roundHistory = gameState.roundHistory || [];
    const contradictionCount = roundHistory.filter((r) => r.contradiction).length;
    const latestRecord =
      roundHistory.length > 0
        ? roundHistory[roundHistory.length - 1]
        : undefined;

    const showRemoteEndTerm =
      !isTableView &&
      gameState[PARAM_STATE] === STATE_POST_LEGISLATIVE &&
      this.state.name === gameState[PARAM_PRESIDENT];

    const showRemoteDeclareBar =
      !isTableView &&
      gameState.state === LobbyState.POST_LEGISLATIVE &&
      Boolean(gameState.canDeclare) &&
      (this.state.name === gameState.president ||
        this.state.name === gameState.chancellor);

    const coachBlocked = Boolean(
      this.state.pinModalOpen ||
        this.state.showGuide ||
        this.state.showActaModal ||
        this.state.viewingDecree ||
        this.state.showCrisisModal
    );

    const showRemoteInfiltratorOath =
      !isTableView &&
      gameState.state === LobbyState.INFILTRATOR_OATH &&
      gameState.players?.[this.state.name]?.id === Role.INFILTRATOR;

    return (
      <div
        className="app-shell App game-page-root"
        style={{ textAlign: "center" }}
      >
        {this.renderTopBar()}

        <CustomAlert show={this.state.showAlert && !showRemoteInfiltratorOath}>
          {this.state.alertContent}
        </CustomAlert>

        {showRemoteInfiltratorOath && (
          <CustomAlert show={true}>
            <InfiltratorOathPrompt sendWSCommand={this.sendWSCommand} />
          </CustomAlert>
        )}

        <EventBar
          show={this.state.showEventBar}
          message={this.state.eventBarMessage}
        />

        {isTableView && (
          <PinPadModal
            open={this.state.pinModalOpen}
            target={this.state.pinTarget}
            actionHint={this.state.pinActionHint}
            viewIntent={this.state.pinViewIntent}
            localPlayers={localPlayers}
            icons={gameState.icon || this.state.icons}
            privateView={this.state.privateView}
            investigationResult={this.state.tableInvestigationResult}
            awaitingInvestigation={this.state.awaitingTableInvestigation}
            pinError={this.state.pinError}
            pinErrorSeq={this.state.pinErrorSeq}
            unlocking={this.state.pinUnlocking}
            onChooseTarget={(playerName) =>
              this.setState({ pinTarget: playerName, pinError: "" })
            }
            onSubmitPin={this.handleSubmitPin}
            onAckRoleReveal={this.handleAckRoleReveal}
            onDelegatedAction={this.sendDelegatedCommand}
            onShowError={this.showSnackBar}
            onLock={this.handleLockTable}
          />
        )}

        <ActaDrawerModal
          open={this.state.showActaModal}
          initialTab={this.state.actaInitialTab}
          enactedLiberalPolicies={gameState.enactedLiberalPolicies || []}
          enactedFascistPolicies={gameState.enactedFascistPolicies || []}
          roundHistory={roundHistory}
          activeCrisis={gameState.activeCrisis}
          leakedTopPolicy={gameState.leakedTopPolicy}
          onClose={() => this.setState({ showActaModal: false })}
        />

        <DecreeViewerModal
          card={this.state.viewingDecree}
          onClose={() => this.setState({ viewingDecree: null })}
        />

        {this.renderCrisisModal()}

        <GuidedCoachOverlay
          enabled={this.state.guidedMode}
          blockedByModal={coachBlocked}
          gameState={gameState}
          matchKey={this.state.guidedMatchKey}
          onDisableGuide={() => this.setState({ guidedMode: false })}
        />

        <main className="game-shell">
          <section className="players-band" aria-label="Jugadores en mesa">
            <PlayerDisplay
              gameState={gameState}
              user={isTableView ? "" : this.state.name}
              showVotes={this.state.showVotes}
              showBusy={this.state.allAnimationsFinished}
              playerDisabledFilter={DISABLE_EXECUTED_PLAYERS}
            />
          </section>

          <div className="status-ribbon">
            <StatusBar>{this.state.statusBarText}</StatusBar>

            {crisisMeta && (
              <button
                type="button"
                className="crisis-pill"
                onClick={() => this.setState({ showCrisisModal: true })}
                title="Toca para ver detalles de la crisis"
              >
                {crisisMeta.icon} {crisisMeta.shortLabel}
              </button>
            )}

            {showRemoteEndTerm && (
              <button
                type="button"
                className="btn-primary"
                onClick={() => {
                  this.sendWSCommand({ command: WSCommandType.END_TERM });
                }}
              >
                TERMINAR MANDATO
              </button>
            )}
          </div>

          {showRemoteDeclareBar && (
            <DeclarationBar
              roleInGov={
                this.state.name === gameState.president
                  ? "PRESIDENT"
                  : "CHANCELLOR"
              }
              presidentDrawSize={
                (latestRecord && latestRecord.presidentDrawSize) ||
                (gameState.activeCrisis === "EMERGENCY_DRAW" ? 4 : 3)
              }
              selectedClaim={
                this.state.remoteDeclaredClaim ||
                (this.state.name === gameState.president
                  ? latestRecord?.presidentClaim
                  : latestRecord?.chancellorClaim)
              }
              onDeclare={(claim) => {
                this.setState({ remoteDeclaredClaim: claim });
                this.sendWSCommand({
                  command: WSCommandType.REGISTER_DECLARATION,
                  claim,
                });
                this.showSnackBar("Declaración registrada en el Libro de Actas.");
              }}
            />
          )}

          <div className="tabletop-workspace">
            <div className="tabletop-main">
              <Board
                gameMode={activeMode}
                numPlayers={gameState.playerOrder.length}
                numFascistPolicies={this.state.fascistPolicies}
                numLiberalPolicies={this.state.liberalPolicies}
                liberalPoliciesToWin={gameState.liberalPoliciesToWin}
                fascistPoliciesToWin={gameState.fascistPoliciesToWin}
                minPoliciesForHitlerWin={gameState.minPoliciesForHitlerWin}
                vetoUnlockThreshold={gameState.vetoUnlockThreshold}
                enactedLiberalPolicies={gameState.enactedLiberalPolicies}
                enactedFascistPolicies={gameState.enactedFascistPolicies}
                electionTracker={this.state.electionTracker}
                onSelectEnactedPolicy={(card: PolicyCard) =>
                  this.setState({ viewingDecree: card })
                }
              />
            </div>

            <aside className="tabletop-side" aria-label="Mazos y resumen">
              <div className="compact-decks">
                <div
                  className="compact-deck-pill"
                  title="Cartas en el mazo de robo"
                >
                  <span>🃏 Mazo</span>
                  <strong>{this.state.drawDeckSize}</strong>
                </div>
                <div
                  className="compact-deck-pill"
                  title="Cartas en el descarte"
                >
                  <span>🗂️ Descarte</span>
                  <strong>{this.state.discardDeckSize}</strong>
                </div>
              </div>

              <PlayerPolicyStatus
                numFascistPolicies={this.state.fascistPolicies}
                numLiberalPolicies={this.state.liberalPolicies}
                playerCount={gameState.playerOrder.length}
                totalLiberalCards={activeMode === "EPIC" ? 9 : 6}
                totalFascistCards={activeMode === "EPIC" ? 15 : 11}
              />

              <button
                type="button"
                className="btn-secondary"
                onClick={() =>
                  this.setState({
                    showActaModal: true,
                    actaInitialTab:
                      contradictionCount > 0 ? "acta" : "gaceta",
                  })
                }
              >
                📜 Gaceta y Acta
                {contradictionCount > 0 && (
                  <span className="acta-contradiction">
                    ⚠️ {contradictionCount}
                  </span>
                )}
              </button>
            </aside>
          </div>

          {isTableView && !gameFinished && (
            <TableActionDock
              gameState={gameState}
              localPlayers={localPlayers}
              pendingLocalActions={pendingLocalActions}
              onSelectPlayerAction={(playerName, action) => {
                this.setState({
                  pinModalOpen: true,
                  pinTarget: playerName,
                  pinActionHint: action,
                  pinViewIntent: action ? "ACTION" : "VIEW_ROLE",
                  pinError: "",
                  pinUnlocking: false,
                  privateView: null,
                  tableInvestigationResult: null,
                });
              }}
              onConsultRole={() => {
                const autoTarget =
                  localPlayers.length === 1 ? localPlayers[0] : "";
                this.setState({
                  pinModalOpen: true,
                  pinTarget: autoTarget,
                  pinActionHint: "",
                  pinViewIntent: "VIEW_ROLE",
                  pinError: "",
                  pinUnlocking: false,
                  privateView: null,
                  tableInvestigationResult: null,
                });
              }}
            />
          )}
        </main>

        <div style={{ textAlign: "center" }}>
          <div id="snackbar">{this.state.snackbarMessage}</div>
        </div>
      </div>
    );
  }

  render() {
    let pageRender;
    switch (this.state.page) {
      case PAGE.LOBBY:
        pageRender = this.renderLobbyPage();
        break;
      case PAGE.GAME:
        pageRender = this.renderGamePage();
        break;
      case PAGE.LOGIN:
      default:
        pageRender = this.renderLoginPage();
    }

    return (
      <>
        <HelmetMetaData />
        {pageRender}
        <HowToPlayModal
          open={this.state.showGuide}
          isFirstVisit={this.state.isFirstVisitGuide}
          onClose={this.handleCloseGuide}
        />
      </>
    );
  }
}

export default App;

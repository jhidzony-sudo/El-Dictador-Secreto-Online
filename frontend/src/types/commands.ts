import { GameMode } from "./game";

export enum WSCommandType {
  PING = "ping",
  START_GAME = "start-game",
  GET_STATE = "get-state",
  SET_GAME_MODE = "set-game-mode",
  REGISTER_CHANCELLOR_VETO = "chancellor-veto",
  REGISTER_PRESIDENT_VETO = "president-veto",
  REGISTER_PEEK = "register-peek",
  END_TERM = "end-term",
  // Select an icon
  SELECT_ICON = "select-icon",
  // Select a player
  NOMINATE_CHANCELLOR = "nominate-chancellor",
  REGISTER_EXECUTION = "register-execution",
  REGISTER_SPECIAL_ELECTION = "register-special-election",
  GET_INVESTIGATION = "get-investigation",
  // Epic powers & Acta declarations
  REGISTER_BAN_CHANCELLOR = "register-ban-chancellor",
  REGISTER_BLUE_AUDIT = "register-blue-audit",
  REGISTER_BLUE_IMMUNITY = "register-blue-immunity",
  REGISTER_DECLARATION = "register-declaration",
  SWEAR_OATH = "swear-oath",
  // Voting action
  REGISTER_VOTE = "register-vote",
  // Policy action
  REGISTER_CHANCELLOR_CHOICE = "register-chancellor-choice",
  REGISTER_PRESIDENT_CHOICE = "register-president-choice",
  // Table mode management & PIN privacy
  ADD_LOCAL_PLAYER = "add-local-player",
  REMOVE_LOCAL_PLAYER = "remove-local-player",
  SELECT_LOCAL_ICON = "select-local-icon",
  KICK_PLAYER = "kick-player",
  UNLOCK_PLAYER = "unlock-player",
  ACK_ROLE_REVEAL = "ack-role-reveal",
  LOCK_TABLE = "lock-table",
}

/** All possible commands and associated parameters. */
export type ServerRequestPayload =
  | { command: WSCommandType.PING }
  | { command: WSCommandType.START_GAME }
  | { command: WSCommandType.GET_STATE }
  | { command: WSCommandType.SET_GAME_MODE; mode: GameMode }
  | { command: WSCommandType.REGISTER_CHANCELLOR_VETO }
  | { command: WSCommandType.REGISTER_PRESIDENT_VETO; veto: boolean }
  | { command: WSCommandType.REGISTER_PEEK }
  | { command: WSCommandType.END_TERM }
  | { command: WSCommandType.SELECT_ICON; icon: string }
  | { command: WSCommandType.NOMINATE_CHANCELLOR; target: string }
  | { command: WSCommandType.REGISTER_EXECUTION; target: string }
  | { command: WSCommandType.REGISTER_SPECIAL_ELECTION; target: string }
  | { command: WSCommandType.GET_INVESTIGATION; target: string }
  | { command: WSCommandType.REGISTER_BAN_CHANCELLOR; target: string }
  | { command: WSCommandType.REGISTER_BLUE_AUDIT; choice: number }
  | { command: WSCommandType.REGISTER_BLUE_IMMUNITY; target: string }
  | { command: WSCommandType.REGISTER_DECLARATION; claim: string }
  | { command: WSCommandType.SWEAR_OATH; alliance: "LIBERAL" | "FASCIST" }
  | { command: WSCommandType.REGISTER_VOTE; vote: boolean }
  | { command: WSCommandType.REGISTER_CHANCELLOR_CHOICE; choice: number }
  | { command: WSCommandType.REGISTER_PRESIDENT_CHOICE; choice: number }
  | {
      command: WSCommandType.ADD_LOCAL_PLAYER;
      target: string;
      pin: string;
      icon?: string;
    }
  | { command: WSCommandType.REMOVE_LOCAL_PLAYER; target: string }
  | {
      command: WSCommandType.SELECT_LOCAL_ICON;
      target: string;
      icon: string;
    }
  | { command: WSCommandType.KICK_PLAYER; target: string }
  | { command: WSCommandType.UNLOCK_PLAYER; target: string; pin: string }
  | {
      command: WSCommandType.ACK_ROLE_REVEAL;
      actor: string;
      unlockToken: string;
    }
  | { command: WSCommandType.LOCK_TABLE };

export type SendWSCommand = (payload: ServerRequestPayload) => void;

export type WSCommand = {
  lobby: string;
  name?: string;
  tableToken?: string;
  actor?: string;
  unlockToken?: string;
} & ServerRequestPayload;


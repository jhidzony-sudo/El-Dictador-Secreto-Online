import React, { ReactElement, useRef, useState } from "react";
import Player from "./Player";
import {
  PLAYER_IDENTITY,
  PARAM_CHANCELLOR,
  PARAM_STATE,
  STATE_CHANCELLOR_NOMINATION,
  STATE_LEGISLATIVE_PRESIDENT,
  STATE_LEGISLATIVE_PRESIDENT_VETO,
  STATE_PP_PEEK,
  STATE_PP_ELECTION,
  STATE_PP_EXECUTION,
  STATE_PP_INVESTIGATE,
  STATE_PP_BAN_CHANCELLOR,
  STATE_PP_BLUE_AUDIT,
  STATE_PP_BLUE_IMMUNITY,
  STATE_POST_LEGISLATIVE,
  STATE_LEGISLATIVE_CHANCELLOR,
  STATE_CHANCELLOR_VOTING,
} from "../constants";
import "./PlayerDisplay.css";
import { GameState, Role } from "../types";
import { doesHitlerKnowFascists, getMatchDictator, isVictoryState } from "../utils";

// <editor-fold desc="Player Filters">

export const DISABLE_NONE = () => {
  return "";
};

export const DISABLE_EXECUTED_PLAYERS = (
  name: string,
  gameState: GameState
) => {
  if (!gameState.players[name] || !gameState.players[name].alive) {
    return "EJECUTADO";
  }
  return "";
};

export const DISABLE_INVESTIGATED_PLAYERS = (
  name: string,
  gameState: GameState
) => {
  if (!gameState.players[name] || !gameState.players[name].alive) {
    return "EJECUTADO";
  } else if (gameState.players[name].investigated) {
    return "INVESTIGADO";
  }
  return "";
};

export const DISABLE_TERM_LIMITED_PLAYERS = (
  name: string,
  gameState: GameState
) => {
  let livingPlayers = 0;
  for (let playerIndex in gameState.playerOrder) {
    let playerName = gameState.playerOrder[playerIndex];
    if (gameState.players[playerName] && gameState.players[playerName].alive) {
      livingPlayers++;
    }
  }

  if (!gameState.players[name] || !gameState.players[name].alive) {
    return "EJECUTADO";
  }

  const isTermAmnesty = gameState.activeCrisis === "TERM_AMNESTY";

  if (gameState.bannedChancellor && gameState.bannedChancellor === name) {
    // Check if there is at least one other eligible living non-president candidate
    const hasOtherEligible = (gameState.playerOrder || []).some((p) => {
      if (p === name || p === gameState.president) return false;
      if (!gameState.players[p] || !gameState.players[p].alive) return false;
      if (!isTermAmnesty) {
        if (gameState.lastChancellor === p) return false;
        if (gameState.lastPresident === p && livingPlayers > 5) return false;
      }
      return true;
    });
    if (hasOtherEligible) {
      return "INHABILITADO";
    }
  }

  if (!isTermAmnesty) {
    if (gameState.lastChancellor === name) {
      return "INELEGIBLE";
    } else if (gameState.lastPresident === name && livingPlayers > 5) {
      return "INELEGIBLE";
    }
  }

  return "";
};

// </editor-fold>

type PlayerDisplayProps = {
  user: string;
  gameState: GameState;
  players?: string[];
  playerDisabledFilter?: (playerName: string, gameState: GameState) => string;
  onSelection?: (playerName: string) => void;
  selection?: string;
  useAsButtons?: boolean;
  showVotes?: boolean;
  showLabels?: boolean;
  showRoles?: boolean;
  showBusy?: boolean;
  includeUser?: boolean;
};

const defaultProps: Partial<PlayerDisplayProps> = {
  playerDisabledFilter: DISABLE_EXECUTED_PLAYERS,
  useAsButtons: false,
  includeUser: true,
  showVotes: false,
  showRoles: false,
  showLabels: true,
};

/**
 * Displays a row of player icons and handles displaying busy status, votes, and roles where applicable.
 */
export default function PlayerDisplay(
  inputProps: PlayerDisplayProps
): ReactElement {
  const props = {
    ...defaultProps,
    ...inputProps,
  } as Required<PlayerDisplayProps>;

  const [isPlayingVoteAnimation, setIsPlayingVoteAnimation] = useState(false);
  const [playerVotesVisible, setPlayerVotesVisible] = useState<number>(0);
  const playerVoteAnimations = useRef<NodeJS.Timeout[]>([]);

  const getPlayerOrder = (): string[] => {
    let basePlayers;
    if (props.players === undefined) {
      basePlayers = props.gameState.playerOrder || [];
    } else {
      basePlayers = props.players;
    }

    if (!props.includeUser) {
      return basePlayers.filter((player) => player !== props.user);
    }
    return basePlayers;
  };

  const getBusyPlayerSet = (): Set<string> => {
    const game = props.gameState;
    const busyPlayers = new Set<string>([]);
    switch (game[PARAM_STATE]) {
      case STATE_CHANCELLOR_NOMINATION:
      case STATE_LEGISLATIVE_PRESIDENT:
      case STATE_LEGISLATIVE_PRESIDENT_VETO:
      case STATE_PP_PEEK:
      case STATE_PP_ELECTION:
      case STATE_PP_EXECUTION:
      case STATE_PP_INVESTIGATE:
      case STATE_PP_BAN_CHANCELLOR:
      case STATE_PP_BLUE_AUDIT:
      case STATE_PP_BLUE_IMMUNITY:
      case STATE_POST_LEGISLATIVE:
        if (game.president) {
          busyPlayers.add(game.president);
        }
        break;
      case STATE_LEGISLATIVE_CHANCELLOR:
        if (game[PARAM_CHANCELLOR]) {
          busyPlayers.add(game[PARAM_CHANCELLOR]);
        }
        break;
      case STATE_CHANCELLOR_VOTING: {
        const playerOrder = getPlayerOrder();
        for (let i = 0; i < playerOrder.length; i++) {
          const name = playerOrder[i];
          const pData = game.players[name];
          const isAlive = pData ? pData.alive : false;
          if (
            game.userVotes &&
            !Object.prototype.hasOwnProperty.call(game.userVotes, name) &&
            isAlive
          ) {
            busyPlayers.add(name);
          }
        }
        break;
      }
      default:
        break;
    }
    return busyPlayers;
  };

  const shouldShowRole = (
    gameState: GameState,
    playerName: string
  ): boolean => {
    const otherPlayer = gameState.players[playerName];
    const otherRole = otherPlayer ? otherPlayer.id : undefined;

    if (otherRole === undefined) {
      return false;
    }
    if (isVictoryState(gameState.state)) {
      return true;
    }
    if (gameState.isTableView) {
      return false;
    }

    const myPlayer = props.user ? gameState.players[props.user] : undefined;
    const myRole = myPlayer ? myPlayer.id : undefined;

    if (
      myRole === Role.FASCIST ||
      (myRole === Role.HITLER && doesHitlerKnowFascists(gameState))
    ) {
      return otherRole !== Role.LIBERAL;
    } else {
      return otherRole !== undefined;
    }
  };

  const onPlayerSelected = (name: string): void => {
    if (
      props.playerDisabledFilter &&
      props.playerDisabledFilter(name, props.gameState) === "" &&
      props.useAsButtons &&
      name !== props.selection
    ) {
      props.onSelection && props.onSelection(name);
    }
  };

  const renderPlayer = (start: number, end: number): JSX.Element[] => {
    const players = props.gameState.players || {};
    const playerOrder = getPlayerOrder();
    const busyPlayers = getBusyPlayerSet();
    const dictatorName = getMatchDictator(
      props.gameState.playerOrder,
      props.gameState.dictatorName
    );
    const isOpenBallotVoting =
      props.gameState.state === STATE_CHANCELLOR_VOTING &&
      props.gameState.activeCrisis === "OPEN_BALLOT";

    return playerOrder
      .slice(start, end)
      .map((playerName: string, index: number) => {
        const playerData = players[playerName] || {
          alive: true,
          investigated: false,
        };

        let roleText = "";
        if (playerName === props.gameState[PARAM_CHANCELLOR]) {
          roleText = "CANCILLER";
        } else if (playerName === props.gameState.president) {
          roleText = "PRESIDENTE";
        }

        const disabledText = props.playerDisabledFilter!(
          playerName,
          props.gameState
        );
        const disabled = disabledText !== "";

        let label;
        if (props.showLabels) {
          label = <p id="player-display-label">{roleText}</p>;
        }

        const isSelected = props.selection === playerName;
        const onClick = () => {
          onPlayerSelected(playerName);
        };

        const hasOpenVote =
          isOpenBallotVoting &&
          Boolean(
            props.gameState.userVotes &&
              Object.prototype.hasOwnProperty.call(
                props.gameState.userVotes,
                playerName
              )
          );
        const showVote =
          playerData.alive &&
          (index + start < playerVotesVisible || hasOpenVote);

        const isProtected = Boolean(
          playerData.alive &&
            props.gameState.protectedPlayer &&
            props.gameState.protectedPlayer === playerName
        );
        const isBanned = Boolean(
          playerData.alive &&
            props.gameState.bannedChancellor &&
            props.gameState.bannedChancellor === playerName
        );

        return (
          <div id={"player-display-text-container"} key={playerName}>
            {label}
            <Player
              isBusy={
                busyPlayers.has(playerName) &&
                !props.showVotes &&
                props.showBusy
              }
              role={playerData[PLAYER_IDENTITY]}
              dictatorName={dictatorName}
              showRole={shouldShowRole(props.gameState, playerName)}
              highlight={Boolean(props.user) && playerName === props.user}
              disabled={disabled}
              disabledText={disabledText}
              name={playerName}
              useAsButton={props.useAsButtons}
              isSelected={isSelected}
              onClick={onClick}
              showVote={showVote}
              vote={
                props.gameState.userVotes
                  ? props.gameState.userVotes[playerName]
                  : false
              }
              icon={
                (props.gameState.icon && props.gameState.icon[playerName]) ||
                "p_default"
              }
              isProtected={isProtected}
              isBanned={isBanned}
            />
          </div>
        );
      });
  };

  /**
   * Creates the voting animation sequence.
   */
  const setupVoteAnimation = () => {
    const durationMs = 1000;
    const playerOrder = getPlayerOrder();
    const numVotes = playerOrder.length;
    const timePerPlayerMs = durationMs / numVotes;

    setPlayerVotesVisible(0);
    playerVoteAnimations.current = playerOrder.map((_playerName, index) => {
      return setTimeout(() => {
        setPlayerVotesVisible(index + 1);
      }, (index + 1) * timePerPlayerMs);
    });
  };

  const resetVoteAnimation = () => {
    playerVoteAnimations.current.forEach((timeout) => {
      clearTimeout(timeout);
    });
    playerVoteAnimations.current = [];
    setPlayerVotesVisible(0);
  };

  /* Note that there are two player-display-containers, so that the player tiles can be split into two rows if there
   * is insufficient space for them.*/
  const playerOrder = getPlayerOrder();

  // divides the playerOrder at the given index to allow for even groupings if the page is too narrow to fit
  // all players.
  let div1, div2;
  if (playerOrder.length <= 4) {
    // all players can be sorted into the first group.
    div1 = playerOrder.length;
    div2 = playerOrder.length;
  } else if (playerOrder.length <= 8) {
    // divide the players into two groups, with size preference given to the second group.
    div1 = Math.floor(playerOrder.length / 2);
    div2 = playerOrder.length;
  } else {
    div1 = Math.floor(playerOrder.length / 3);
    div2 = Math.floor((playerOrder.length * 2) / 3);
  }

  if (props.showVotes && !isPlayingVoteAnimation) {
    setIsPlayingVoteAnimation(true);
    setupVoteAnimation();
  } else if (!props.showVotes && isPlayingVoteAnimation) {
    setIsPlayingVoteAnimation(false);
    resetVoteAnimation();
  }

  return (
    <div id="player-display">
      <div id="player-display-container">{renderPlayer(0, div1)}</div>
      <div id="player-display-container">{renderPlayer(div1, div2)}</div>
      <div id="player-display-container">
        {renderPlayer(div2, playerOrder.length)}
      </div>
    </div>
  );
}

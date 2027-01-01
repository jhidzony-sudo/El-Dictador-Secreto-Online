import React, { Component } from "react";
import PropTypes from "prop-types";
import "./Board.css";

function getLiberalSlotTag(slotNumber, totalSlots, gameMode) {
  if (slotNumber === totalSlots) {
    return "🕊️ Victoria";
  }
  if (gameMode === "EPIC") {
    if (slotNumber === 3) return "🔍 Auditoría";
    if (slotNumber === 5) return "🛡️ Escudo";
  }
  return `Ley ${slotNumber}`;
}

function getFascistSlotTag(slotNumber, totalSlots, numPlayers, gameMode, vetoThreshold) {
  if (slotNumber === totalSlots) {
    return "☠️ Victoria";
  }
  const vetoSuffix = slotNumber === vetoThreshold ? " · Veto" : "";

  if (gameMode === "EPIC") {
    switch (slotNumber) {
      case 2:
        return "🔍 Investigar";
      case 3:
        return "👁️ Espiar";
      case 4:
        return "⚡ Elección";
      case 5:
        return "🚫 Inhabilitar";
      case 6:
        return `💀 Ejecutar${vetoSuffix}`;
      case 7:
        return "💀 Ejecutar";
      default:
        return `Decreto ${slotNumber}`;
    }
  }

  // CLASSIC mode (6 slots)
  if (numPlayers <= 6) {
    switch (slotNumber) {
      case 3:
        return "👁️ Espiar";
      case 4:
        return "💀 Ejecutar";
      case 5:
        return `💀 Ejecutar${vetoSuffix}`;
      default:
        return `Decreto ${slotNumber}`;
    }
  }
  if (numPlayers <= 8) {
    switch (slotNumber) {
      case 2:
        return "🔍 Investigar";
      case 3:
        return "⚡ Elección";
      case 4:
        return "💀 Ejecutar";
      case 5:
        return `💀 Ejecutar${vetoSuffix}`;
      default:
        return `Decreto ${slotNumber}`;
    }
  }
  // 9-10 players
  switch (slotNumber) {
    case 1:
    case 2:
      return "🔍 Investigar";
    case 3:
      return "⚡ Elección";
    case 4:
      return "💀 Ejecutar";
    case 5:
      return `💀 Ejecutar${vetoSuffix}`;
    default:
      return `Decreto ${slotNumber}`;
  }
}

class Board extends Component {
  renderLiberalTrack() {
    const {
      gameMode,
      numLiberalPolicies,
      liberalPoliciesToWin,
      enactedLiberalPolicies,
      electionTracker,
      onSelectEnactedPolicy,
    } = this.props;

    const totalSlots =
      typeof liberalPoliciesToWin === "number" && liberalPoliciesToWin > 0
        ? liberalPoliciesToWin
        : gameMode === "EPIC"
        ? 7
        : 5;

    const enactedList = Array.isArray(enactedLiberalPolicies)
      ? enactedLiberalPolicies
      : [];

    const slots = [];
    for (let i = 0; i < totalSlots; i++) {
      const isEnacted = i < numLiberalPolicies;
      const card = enactedList[i] || null;
      const slotNumber = i + 1;
      const tag = getLiberalSlotTag(slotNumber, totalSlots, gameMode);
      const displayTitle =
        (card && card.title) || `Ley Democrática #${slotNumber}`;

      if (isEnacted) {
        slots.push(
          <button
            type="button"
            key={`lib-${i}`}
            className="policy-slot enacted liberal"
            title={`${displayTitle} — Toca para leer el decreto`}
            onClick={() => {
              if (onSelectEnactedPolicy) {
                onSelectEnactedPolicy(
                  card || {
                    id: `lib-${slotNumber}`,
                    type: "LIBERAL",
                    title: displayTitle,
                    description:
                      "Decreto democrático promulgado por el parlamento.",
                  }
                );
              }
            }}
          >
            <span className="slot-law-title">{displayTitle}</span>
          </button>
        );
      } else {
        slots.push(
          <div key={`lib-${i}`} className="policy-slot" aria-label={tag}>
            <span className="slot-power-tag">{tag}</span>
          </div>
        );
      }
    }

    return (
      <section
        className="policy-track liberal"
        aria-label={`Leyes Democráticas: ${numLiberalPolicies} de ${totalSlots}`}
      >
        <div className="track-header">
          <span className="track-title">
            🕊️ LEYES DEMOCRÁTICAS ({numLiberalPolicies}/{totalSlots})
          </span>
          <div
            className="election-dots-inline"
            title={`Contador de elecciones fallidas: ${electionTracker} de 3`}
          >
            <span>Caos {electionTracker}/3:</span>
            {[0, 1, 2, 3].map((dotIdx) => (
              <span
                key={dotIdx}
                className={
                  "election-dot" + (dotIdx === electionTracker ? " active" : "")
                }
                aria-label={`Posición ${dotIdx}`}
              />
            ))}
          </div>
        </div>
        <div className="track-slots" style={{ "--slot-count": totalSlots }}>
          {slots}
        </div>
      </section>
    );
  }

  renderFascistTrack() {
    const {
      gameMode,
      numPlayers,
      numFascistPolicies,
      fascistPoliciesToWin,
      minPoliciesForHitlerWin,
      vetoUnlockThreshold,
      enactedFascistPolicies,
      onSelectEnactedPolicy,
    } = this.props;

    const totalSlots =
      typeof fascistPoliciesToWin === "number" && fascistPoliciesToWin > 0
        ? fascistPoliciesToWin
        : gameMode === "EPIC"
        ? 8
        : 6;

    const minHitler =
      typeof minPoliciesForHitlerWin === "number" && minPoliciesForHitlerWin > 0
        ? minPoliciesForHitlerWin
        : gameMode === "EPIC"
        ? 5
        : 3;

    const vetoAt =
      typeof vetoUnlockThreshold === "number" && vetoUnlockThreshold > 0
        ? vetoUnlockThreshold
        : gameMode === "EPIC"
        ? 6
        : 5;

    const enactedList = Array.isArray(enactedFascistPolicies)
      ? enactedFascistPolicies
      : [];

    const hitlerZoneActive = numFascistPolicies >= minHitler;

    const slots = [];
    for (let i = 0; i < totalSlots; i++) {
      const isEnacted = i < numFascistPolicies;
      const card = enactedList[i] || null;
      const slotNumber = i + 1;
      const isHitlerZone = i >= minHitler;
      const tag = getFascistSlotTag(
        slotNumber,
        totalSlots,
        numPlayers,
        gameMode,
        vetoAt
      );
      const displayTitle =
        (card && card.title) || `Ley Autoritaria #${slotNumber}`;

      if (isEnacted) {
        slots.push(
          <button
            type="button"
            key={`fas-${i}`}
            className={
              "policy-slot enacted fascist" +
              (isHitlerZone ? " hitler-zone" : "")
            }
            title={`${displayTitle} — Toca para leer el decreto`}
            onClick={() => {
              if (onSelectEnactedPolicy) {
                onSelectEnactedPolicy(
                  card || {
                    id: `fas-${slotNumber}`,
                    type: "FASCIST",
                    title: displayTitle,
                    description:
                      "Decreto autoritario promulgado durante la partida.",
                  }
                );
              }
            }}
          >
            <span className="slot-law-title">{displayTitle}</span>
          </button>
        );
      } else {
        slots.push(
          <div
            key={`fas-${i}`}
            className={"policy-slot" + (isHitlerZone ? " hitler-zone" : "")}
            aria-label={tag}
          >
            <span className="slot-power-tag">{tag}</span>
          </div>
        );
      }
    }

    return (
      <section
        className="policy-track fascist"
        aria-label={`Leyes Autoritarias: ${numFascistPolicies} de ${totalSlots}`}
      >
        <div className="track-header">
          <span className="track-title">
            ☠️ LEYES AUTORITARIAS ({numFascistPolicies}/{totalSlots})
          </span>
          <span
            style={{
              fontSize: "0.7rem",
              fontWeight: 700,
              color: hitlerZoneActive ? "#fde68a" : "rgba(254, 202, 202, 0.72)",
              letterSpacing: "0.04em",
            }}
          >
            {hitlerZoneActive
              ? "⚠️ ZONA HITLER ACTIVA (Canciller = Victoria)"
              : `Zona Hitler desde ${minHitler} rojas · Veto en ${vetoAt}`}
          </span>
        </div>
        <div className="track-slots" style={{ "--slot-count": totalSlots }}>
          {slots}
        </div>
      </section>
    );
  }

  render() {
    return (
      <div className="vector-board">
        {this.renderLiberalTrack()}
        {this.renderFascistTrack()}
      </div>
    );
  }
}

Board.propTypes = {
  gameMode: PropTypes.string,
  numPlayers: PropTypes.number,
  numLiberalPolicies: PropTypes.number,
  numFascistPolicies: PropTypes.number,
  liberalPoliciesToWin: PropTypes.number,
  fascistPoliciesToWin: PropTypes.number,
  minPoliciesForHitlerWin: PropTypes.number,
  vetoUnlockThreshold: PropTypes.number,
  enactedLiberalPolicies: PropTypes.array,
  enactedFascistPolicies: PropTypes.array,
  electionTracker: PropTypes.number,
  onSelectEnactedPolicy: PropTypes.func,
};

Board.defaultProps = {
  gameMode: "CLASSIC",
  numPlayers: 5,
  numLiberalPolicies: 0,
  numFascistPolicies: 0,
  electionTracker: 0,
  enactedLiberalPolicies: [],
  enactedFascistPolicies: [],
};

export default Board;
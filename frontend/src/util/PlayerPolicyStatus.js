import React, { Component } from "react";
import PropTypes from "prop-types";
import IconFascist from "../assets/player-icon-fascist.png";
import IconHitler from "../assets/player-icon-hitler.png";
import IconLiberal from "../assets/player-icon-liberal.png";

import "./PlayerPolicyStatus.css";

const NUM_HITLER_PLAYERS = 1;
const DEFAULT_FASCIST_POLICIES = 11;
const DEFAULT_LIBERAL_POLICIES = 6;

class PlayerPolicyStatus extends Component {
  render() {
    let fascistPlayers;
    const props = this.props;
    if (props.playerCount <= 6) {
      fascistPlayers = 1;
    } else if (props.playerCount <= 8) {
      fascistPlayers = 2;
    } else {
      fascistPlayers = 3;
    }
    const liberalPlayers = Math.max(
      0,
      props.playerCount - fascistPlayers - NUM_HITLER_PLAYERS
    );

    const maxLib =
      typeof props.totalLiberalCards === "number"
        ? props.totalLiberalCards
        : DEFAULT_LIBERAL_POLICIES;
    const maxFas =
      typeof props.totalFascistCards === "number"
        ? props.totalFascistCards
        : DEFAULT_FASCIST_POLICIES;

    const remainingLib = Math.max(0, maxLib - props.numLiberalPolicies);
    const remainingFas = Math.max(0, maxFas - props.numFascistPolicies);

    return (
      <div id={"pps-container"}>
        <p id={"pps-text"}>Roles:</p>
        <div id={"pps-icon-container"}>
          <img id="pps-icon" src={IconLiberal} alt={"Demócrata"} />
          <p id={"pps-icon-number"} className={"highlight-blue"}>
            {liberalPlayers}
          </p>
          <img id="pps-icon" src={IconFascist} alt={"Autoritario"} />
          <p id={"pps-icon-number"} className={"highlight"}>
            {fascistPlayers}
          </p>
          <img id="pps-icon" src={IconHitler} alt={"Hitler"} />
          <p id={"pps-icon-number"} className={"highlight"}>
            {NUM_HITLER_PLAYERS}
          </p>
        </div>

        <p id={"pps-text"}>En juego:</p>
        <div id={"pps-icon-container"}>
          <img
            id="pps-icon"
            className={"highlight-blue"}
            src={IconLiberal}
            alt={"Leyes Democráticas restantes"}
          />
          <p id={"pps-icon-number"} className={"highlight-blue"}>
            {remainingLib}
          </p>
          <img
            id="pps-icon"
            className={"highlight"}
            src={IconFascist}
            alt={"Leyes Autoritarias restantes"}
          />
          <p id={"pps-icon-number"} className={"highlight"}>
            {remainingFas}
          </p>
        </div>
      </div>
    );
  }
}

PlayerPolicyStatus.propTypes = {
  numFascistPolicies: PropTypes.number.isRequired,
  numLiberalPolicies: PropTypes.number.isRequired,
  playerCount: PropTypes.number.isRequired,
  totalLiberalCards: PropTypes.number,
  totalFascistCards: PropTypes.number,
};

PlayerPolicyStatus.defaultProps = {
  totalLiberalCards: DEFAULT_LIBERAL_POLICIES,
  totalFascistCards: DEFAULT_FASCIST_POLICIES,
};

export default PlayerPolicyStatus;
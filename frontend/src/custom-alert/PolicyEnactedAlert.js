import React, { Component } from "react";
import PropTypes from "prop-types";
import ButtonPrompt from "./ButtonPrompt";

import "./PolicyEnactedAlert.css";
import "../util/PolicyDisplay.css";
import { LIBERAL } from "../constants";

class PolicyEnactedAlert extends Component {
  render() {
    const { policyType, policyCard, byChaos, hideAlert } = this.props;
    const effectiveType =
      (policyCard && policyCard.type) || policyType || LIBERAL;
    const isLiberal = effectiveType === LIBERAL;
    const title =
      (policyCard && policyCard.title) ||
      (isLiberal ? "Ley Democrática" : "Ley Autoritaria");
    const description = (policyCard && policyCard.description) || "";

    return (
      <ButtonPrompt
        renderLabel={() => {
          return (
            <div
              style={{
                display: "flex",
                alignItems: "center",
                justifyContent: "space-between",
                gap: "8px",
                flexWrap: "wrap",
                marginBottom: "8px",
              }}
            >
              <h2 className="left-align" style={{ margin: 0 }}>
                LEY PROMULGADA
              </h2>
              {byChaos && (
                <span className="crisis-pill">
                  ⚡ Promulgada por Caos (3 elecciones fallidas)
                </span>
              )}
            </div>
          );
        }}
        buttonText={"ENTENDIDO"}
        buttonOnClick={hideAlert}
      >
        <div
          style={{
            display: "flex",
            justifyContent: "center",
            margin: "12px 0 16px",
          }}
        >
          <div
            className={"law-card " + (isLiberal ? "liberal" : "fascist")}
            style={{ maxWidth: "420px", width: "100%" }}
          >
            <div className="law-card-badge">
              {isLiberal ? "🕊️ LEY DEMOCRÁTICA" : "☠️ LEY AUTORITARIA"}
            </div>
            <div className="law-card-title" style={{ fontSize: "1.08rem" }}>
              {title}
            </div>
            {description ? (
              <p className="law-decree-text">{description}</p>
            ) : (
              <p className="law-decree-text">
                {isLiberal
                  ? "El parlamento aprobó una nueva garantía institucional para la república."
                  : "El régimen avanzó un paso más en la concentración de poder autoritario."}
              </p>
            )}
          </div>
        </div>
      </ButtonPrompt>
    );
  }
}

PolicyEnactedAlert.propTypes = {
  hideAlert: PropTypes.func.isRequired,
  policyType: PropTypes.string.isRequired,
  policyCard: PropTypes.object,
  byChaos: PropTypes.bool,
};

PolicyEnactedAlert.defaultProps = {
  policyCard: null,
  byChaos: false,
};

export default PolicyEnactedAlert;


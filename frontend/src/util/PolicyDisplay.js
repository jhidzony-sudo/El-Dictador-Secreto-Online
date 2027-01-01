import React, { Component } from "react";
import PropTypes from "prop-types";
import "./PolicyDisplay.css";
import { LIBERAL } from "../constants";

class PolicyDisplay extends Component {
  constructor(props) {
    super(props);
    this.state = {
      expandedIndices: {},
    };
    this.toggleDecree = this.toggleDecree.bind(this);
  }

  componentDidUpdate(prevProps) {
    if (
      prevProps.policies !== this.props.policies ||
      prevProps.policyCards !== this.props.policyCards
    ) {
      this.setState({ expandedIndices: {} });
    }
  }

  toggleDecree(e, index) {
    e.stopPropagation();
    this.setState((prev) => ({
      expandedIndices: {
        ...prev.expandedIndices,
        [index]: !prev.expandedIndices[index],
      },
    }));
  }

  getNormalizedCards() {
    const { policyCards, policies } = this.props;
    if (Array.isArray(policyCards) && policyCards.length > 0) {
      return policyCards.map((c, idx) => {
        const isLib = c.type === LIBERAL;
        return {
          id: c.id || `card-${idx}`,
          type: c.type,
          title:
            c.title || (isLib ? "Ley Democrática" : "Ley Autoritaria"),
          description: c.description || "",
        };
      });
    }
    return (policies || []).map((item, idx) => {
      if (item && typeof item === "object") {
        const isLib = item.type === LIBERAL;
        return {
          id: item.id || `card-${idx}`,
          type: item.type,
          title:
            item.title || (isLib ? "Ley Democrática" : "Ley Autoritaria"),
          description: item.description || "",
        };
      }
      const isLib = item === LIBERAL;
      return {
        id: `type-${idx}`,
        type: item,
        title: isLib ? "Ley Democrática" : "Ley Autoritaria",
        description: "",
      };
    });
  }

  render() {
    const cards = this.getNormalizedCards();
    const { allowSelection, selection, onClick, showOrderBadges } = this.props;

    return (
      <div id="legislative-policy-container">
        {cards.map((card, index) => {
          const isLiberal = card.type === LIBERAL;
          const isSelected = allowSelection && index === selection;
          const isExpanded = Boolean(this.state.expandedIndices[index]);
          const hasDescription = Boolean(
            card.description && card.description.trim().length > 0
          );

          const cardClass =
            "law-card " +
            (isLiberal ? "liberal" : "fascist") +
            (allowSelection ? " selectable" : "") +
            (isSelected ? " selected" : "");

          return (
            <div
              key={card.id + "-" + index}
              className={cardClass}
              role={allowSelection ? "button" : undefined}
              tabIndex={allowSelection ? 0 : undefined}
              aria-pressed={allowSelection ? isSelected : undefined}
              onClick={() => {
                if (allowSelection && onClick) {
                  onClick(index);
                }
              }}
              onKeyDown={(e) => {
                if (
                  allowSelection &&
                  onClick &&
                  (e.key === "Enter" || e.key === " ")
                ) {
                  e.preventDefault();
                  onClick(index);
                }
              }}
            >
              <div className="law-card-badge">
                {showOrderBadges ? `#${index + 1} · ` : ""}
                {isLiberal ? "🕊️ LEY DEMOCRÁTICA" : "☠️ LEY AUTORITARIA"}
              </div>

              <div className="law-card-title">{card.title}</div>

              {hasDescription && (
                <>
                  <button
                    type="button"
                    className="law-read-btn"
                    onClick={(e) => this.toggleDecree(e, index)}
                  >
                    {isExpanded ? "Ocultar decreto ▲" : "Leer decreto ▼"}
                  </button>
                  {isExpanded && (
                    <p className="law-decree-text">{card.description}</p>
                  )}
                </>
              )}
            </div>
          );
        })}
      </div>
    );
  }
}

PolicyDisplay.propTypes = {
  policies: PropTypes.array,
  policyCards: PropTypes.array,
  onClick: PropTypes.func,
  selection: PropTypes.number,
  allowSelection: PropTypes.bool,
  showOrderBadges: PropTypes.bool,
};

PolicyDisplay.defaultProps = {
  policies: [],
  policyCards: undefined,
  allowSelection: false,
  showOrderBadges: false,
};

export default PolicyDisplay;


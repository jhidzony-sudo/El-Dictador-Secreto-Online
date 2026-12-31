import React, { Component } from "react";
import "../selectable.css";
import "./IconSelection.css";
import portraits, {
  unlockedPortraits,
  defaultPortrait,
  portraitsAltText,
} from "../assets";

import ButtonPrompt from "./ButtonPrompt";
import { SendWSCommand, WSCommandType } from "../types";

type IconSelectionProps = {
  playerToIcon: Record<string, string>;
  players: string[];
  sendWSCommand: SendWSCommand;
  user: string;
  onConfirm: () => void;
  /** Optional override for table mode local-player icon updates */
  onSelectIcon?: (iconId: string) => void;
  title?: string;
};

class IconSelection extends Component<IconSelectionProps> {
  constructor(props: IconSelectionProps) {
    super(props);
    this.onConfirmButtonClick = this.onConfirmButtonClick.bind(this);
    this.isIconInUseByOther = this.isIconInUseByOther.bind(this);
  }

  isIconInUseByOther(iconID: string): boolean {
    const playerOrder = this.props.players;
    for (let i = 0; i < playerOrder.length; i++) {
      const player = playerOrder[i];
      if (
        player !== this.props.user &&
        this.props.playerToIcon[player] === iconID
      ) {
        return true;
      }
    }
    return false;
  }

  onClickIcon(iconID: string) {
    const currPortrait = this.props.playerToIcon[this.props.user];
    if (iconID === currPortrait || this.isIconInUseByOther(iconID)) {
      return;
    }

    if (this.props.onSelectIcon) {
      this.props.onSelectIcon(iconID);
    } else {
      this.props.sendWSCommand({
        command: WSCommandType.SELECT_ICON,
        icon: iconID,
      });
    }
  }

  onConfirmButtonClick() {
    const current = this.props.playerToIcon[this.props.user];
    if (current && current !== defaultPortrait) {
      this.props.onConfirm();
    }
  }

  render() {
    const currPortrait = this.props.playerToIcon[this.props.user];
    const hasSelection =
      Boolean(currPortrait) && currPortrait !== defaultPortrait;

    return (
      <ButtonPrompt
        label={this.props.title || `RETRATO DE ${this.props.user.toUpperCase()}`}
        renderHeader={() => (
          <>
            <p className="left-align">
              Elige cualquiera de los 20 retratos disponibles y presiona
              confirmar.
            </p>
            <div className="icons-grid">
              {unlockedPortraits.map((portraitID) => {
                if (!portraits[portraitID]) {
                  return null;
                }
                const isSelected = currPortrait === portraitID;
                const isDisabled = this.isIconInUseByOther(portraitID);
                return (
                  <button
                    type="button"
                    key={portraitID}
                    className={
                      "icon-tile" +
                      (isSelected ? " selected" : "") +
                      (isDisabled ? " disabled" : "")
                    }
                    disabled={isDisabled}
                    onClick={() => this.onClickIcon(portraitID)}
                    title={
                      isDisabled
                        ? "En uso por otro jugador"
                        : portraitsAltText[portraitID]
                    }
                    aria-label={portraitsAltText[portraitID]}
                  >
                    <img
                      src={portraits[portraitID]}
                      alt={portraitsAltText[portraitID]}
                      draggable={false}
                    />
                  </button>
                );
              })}
            </div>
          </>
        )}
        renderFooter={() => null}
        buttonDisabled={!hasSelection}
        buttonOnClick={this.onConfirmButtonClick}
      />
    );
  }
}

export default IconSelection;

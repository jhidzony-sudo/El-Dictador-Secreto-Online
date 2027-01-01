import React, { Component } from "react";
import RoleHitler from "../assets/role-hitler.png";
import RoleLiberal1 from "../assets/role-liberal-1.png";
import RoleLiberal2 from "../assets/role-liberal-2.png";
import RoleLiberal3 from "../assets/role-liberal-3.png";
import RoleLiberal4 from "../assets/role-liberal-4.png";
import RoleLiberal5 from "../assets/role-liberal-5.png";
import RoleLiberal6 from "../assets/role-liberal-6.png";
import RoleFascist1 from "../assets/role-fascist-1.png";
import RoleFascist2 from "../assets/role-fascist-2.png";
import RoleFascist3 from "../assets/role-fascist-3.png";

import "./RoleAlert.css";
import { GameState, Role } from "../types";
import { doesHitlerKnowFascists, getMatchDictator } from "../utils";
import portraits, { defaultPortrait } from "../assets";

const LiberalImages = [
  RoleLiberal1,
  RoleLiberal2,
  RoleLiberal3,
  RoleLiberal4,
  RoleLiberal5,
  RoleLiberal6,
];
const LiberalImagesAltText = [
  "Tu rol secreto es DEMÓCRATA. La carta muestra un hombre con gafas y pipa mirando de reojo.",
  "Tu rol secreto es DEMÓCRATA. La carta muestra una mujer elegante con cabello rizado y perlas.",
  "Tu rol secreto es DEMÓCRATA. La carta muestra un hombre con sombrero mirando con curiosidad.",
  "Tu rol secreto es DEMÓCRATA. La carta muestra un hombre de traje con sombrero y bigote recortado.",
  "Tu rol secreto es DEMÓCRATA. La carta muestra una mujer mayor con gafas grandes sosteniendo un chihuahua.",
  "Tu rol secreto es DEMÓCRATA. La carta muestra una mujer con sombrero de sol sonriendo.",
];
const HitlerImages = [RoleHitler];
const FascistImages = [RoleFascist1, RoleFascist2, RoleFascist3];
const FascistImagesAltText = [
  "Tu rol secreto es AUTORITARIO. La carta muestra una serpiente con traje lleno de medallas militares.",
  "Tu rol secreto es AUTORITARIO. La carta muestra una iguana en uniforme militar mostrando los colmillos.",
  "Tu rol secreto es AUTORITARIO. La carta muestra una iguana en uniforme militar mostrando los colmillos.",
];

const formatRoleName = (role: Role | undefined, dictatorName: string): string => {
  switch (role) {
    case Role.LIBERAL:
      return "DEMÓCRATA";
    case Role.FASCIST:
      return "AUTORITARIO";
    case Role.INFILTRATOR:
      return "EL INFILTRADO";
    case Role.HITLER:
      return `EL DICTADOR (${dictatorName.toUpperCase()})`;
    default:
      return "";
  }
};

type RoleAlertProps = {
  role?: Role;
  name: string;
  gameState: GameState;
  dictatorName?: string;
  buttonText?: string;
  onClick: () => void;
};

class RoleAlert extends Component<RoleAlertProps> {
  getRoleImageAndAlt(dictatorName: string): { image: string; alt: string } {
    let images: string[];
    let imageAlts: string[];
    switch (this.props.role) {
      case Role.LIBERAL:
        images = LiberalImages;
        imageAlts = LiberalImagesAltText;
        break;
      case Role.INFILTRATOR:
        images = LiberalImages;
        imageAlts = [
          "Tu rol secreto es EL INFILTRADO. Tu lealtad inicial es secreta e indefinida hasta tu Juramento.",
        ];
        break;
      case Role.FASCIST:
        images = FascistImages;
        imageAlts = FascistImagesAltText;
        break;
      default: // Hitler / El Dictador
        images = HitlerImages;
        imageAlts = [
          `Tu rol secreto es EL DICTADOR (${dictatorName}). La carta muestra un cocodrilo en traje militar mirando fijamente.`,
        ];
    }
    const rawIdx = this.props.gameState.playerOrder.indexOf(this.props.name);
    const playerIndex = rawIdx >= 0 ? rawIdx : 0;
    const roleId = playerIndex % images.length;

    return {
      image: images[roleId],
      alt: imageAlts[roleId],
    };
  }

  renderKnownAllies(dictatorName: string) {
    const { role, name, gameState } = this.props;
    if (role === Role.LIBERAL || role === Role.INFILTRATOR) {
      const sworn = gameState.players?.[name]?.swornAlliance;
      if (role === Role.INFILTRATOR && sworn && sworn !== ("UNASSIGNED" as Role)) {
        return (
          <div className="guide-example-box" style={{ marginTop: "10px", textAlign: "left" }}>
            <strong>Tu Juramento Secreto:</strong>{" "}
            {sworn === Role.LIBERAL
              ? "🕊️ Leal a los Demócratas (irreversible)."
              : "☠️ Leal a los Autoritarios (irreversible)."}
          </div>
        );
      }
      return null;
    }

    const canSeeAllies =
      role === Role.FASCIST ||
      (role === Role.HITLER && doesHitlerKnowFascists(gameState));

    if (!canSeeAllies) {
      const reasonPrefix =
        gameState.gameMode === "EPIC"
          ? "Modo Épico: "
          : `Partida de ${gameState.playerOrder.length} jugadores: `;
      return (
        <div
          className="guide-example-box"
          style={{ marginTop: "12px", textAlign: "left" }}
        >
          <strong>{reasonPrefix}</strong>los otros autoritarios saben que tú eres{" "}
          {dictatorName}, pero tú no sabes quiénes son ellos.
        </div>
      );
    }

    const allies = gameState.playerOrder.filter((p) => {
      if (p === name) return false;
      const pRole = gameState.players[p]?.id;
      return pRole === Role.FASCIST || pRole === Role.HITLER;
    });

    if (allies.length === 0) {
      return null;
    }

    return (
      <div className="guide-example-box" style={{ marginTop: "12px", textAlign: "left" }}>
        <div style={{ fontWeight: 700, marginBottom: "8px" }}>
          Aliados conocidos en esta partida:
        </div>
        <div className="player-badge-row" style={{ flexWrap: "wrap", gap: "8px" }}>
          {allies.map((ally) => {
            const allyRole = gameState.players[ally]?.id;
            const iconKey =
              (gameState.icon && gameState.icon[ally]) || defaultPortrait;
            const badgeLabel =
              allyRole === Role.HITLER
                ? `Dictador (${dictatorName})`
                : "Autoritario";
            return (
              <div key={ally} className="player-chip">
                <img
                  src={portraits[iconKey] || portraits[defaultPortrait]}
                  alt={ally}
                  style={{
                    width: "26px",
                    height: "26px",
                    borderRadius: "50%",
                    objectFit: "cover",
                  }}
                />
                <span>{ally}</span>
                <span className="badge-host">{badgeLabel}</span>
              </div>
            );
          })}
        </div>
      </div>
    );
  }

  render() {
    const gs = this.props.gameState;
    const dictatorName = getMatchDictator(
      gs.playerOrder,
      this.props.dictatorName || gs.dictatorName
    );
    const minForHitlerWin =
      typeof gs.minPoliciesForHitlerWin === "number"
        ? gs.minPoliciesForHitlerWin
        : gs.gameMode === "EPIC"
        ? 5
        : 3;
    const libToWin =
      typeof gs.liberalPoliciesToWin === "number"
        ? gs.liberalPoliciesToWin
        : gs.gameMode === "EPIC"
        ? 7
        : 5;
    const fasToWin =
      typeof gs.fascistPoliciesToWin === "number"
        ? gs.fascistPoliciesToWin
        : gs.gameMode === "EPIC"
        ? 8
        : 6;

    let roleText = [
      `Ganas si eres elegido canciller cuando ya haya ${minForHitlerWin} leyes autoritarias en el tablero, o si se promulgan ${fasToWin} leyes autoritarias.`,
      `Pierdes si se promulgan ${libToWin} leyes democráticas o si eres ejecutado.`,
      "Intenta ganarte la confianza de los demás y apóyate en los otros autoritarios para abrirte camino hacia el poder.",
    ];
    if (this.props.role === Role.FASCIST) {
      roleText = [
        `Ganas si ${dictatorName} es elegido canciller cuando ya haya ${minForHitlerWin} leyes autoritarias, o si se promulgan ${fasToWin} leyes autoritarias.`,
        `Pierdes si se promulgan ${libToWin} leyes democráticas o si ${dictatorName} es ejecutado.`,
        `Aleja las sospechas de ${dictatorName} y busca maneras de sembrar confusión en la partida.`,
      ];
    } else if (this.props.role === Role.LIBERAL) {
      roleText = [
        `Ganas si se promulgan ${libToWin} leyes democráticas, o si ${dictatorName} es ejecutado.`,
        `Pierdes si se promulgan ${fasToWin} leyes autoritarias, o si ${dictatorName} es elegido canciller con ${minForHitlerWin} o más leyes autoritarias.`,
        `Mantén los ojos abiertos y observa acciones sospechosas. ¡Descubre a ${dictatorName} y recuerda que cualquiera podría estar mintiendo!`,
      ];
    }

    const { image, alt } = this.getRoleImageAndAlt(dictatorName);

    return (
      <div>
        <div>
          <h2 id="alert-header" className={"left-align"}>
            ERES: {formatRoleName(this.props.role, dictatorName)}
          </h2>
          <img id="role" src={image} alt={alt} />

          <p className={"left-align"}>{roleText[0]}</p>
          <p className={"left-align"}>{roleText[1]}</p>
          <p className="highlight left-align">{roleText[2]}</p>

          {this.renderKnownAllies(dictatorName)}
        </div>

        <button className="btn-primary" onClick={this.props.onClick}>
          {this.props.buttonText || "ENTENDIDO"}
        </button>
      </div>
    );
  }
}

export default RoleAlert;

import p1 from "./player-portraits/player-portrait-1.svg";
import p2 from "./player-portraits/player-portrait-2.svg";
import p3 from "./player-portraits/player-portrait-3.svg";
import p4 from "./player-portraits/player-portrait-4.svg";
import p5 from "./player-portraits/player-portrait-5.svg";
import p6 from "./player-portraits/player-portrait-6.svg";
import p7 from "./player-portraits/player-portrait-7.svg";
import p8 from "./player-portraits/player-portrait-8.svg";
import p9 from "./player-portraits/player-portrait-9.svg";
import p10 from "./player-portraits/player-portrait-10.svg";
import p11 from "./player-portraits/player-portrait-11.svg";
import p12 from "./player-portraits/player-portrait-12.svg";
import p13 from "./player-portraits/player-portrait-13.svg";
import p14 from "./player-portraits/player-portrait-14.svg";
import p15 from "./player-portraits/player-portrait-15.svg";
import p16 from "./player-portraits/player-portrait-16.svg";
import p17 from "./player-portraits/player-portrait-17.svg";
import p18 from "./player-portraits/player-portrait-18.svg";
import p19 from "./player-portraits/player-portrait-19.svg";
import p20 from "./player-portraits/player-portrait-20.svg";
import p_default from "./player-portraits/player-portrait-default.svg";
import twitter_icon from "./twitter-icon.svg";
import badge_img from "./badge.svg";

const portraits: Record<string, string> = {
  p_default,
  p1,
  p2,
  p3,
  p4,
  p5,
  p6,
  p7,
  p8,
  p9,
  p10,
  p11,
  p12,
  p13,
  p14,
  p15,
  p16,
  p17,
  p18,
  p19,
  p20,
};
export default portraits;

export const defaultPortrait = "p_default";

export const unlockedPortraits: string[] = [
  "p1",
  "p2",
  "p3",
  "p4",
  "p5",
  "p6",
  "p7",
  "p8",
  "p9",
  "p10",
];
export const lockedPortraits: string[] = [
  "p11",
  "p12",
  "p13",
  "p14",
  "p15",
  "p16",
  "p17",
  "p18",
  "p19",
  "p20",
];

export const portraitsAltText: Record<string, string> = {
  p_default: "Sin retrato seleccionado.",
  p1: "Personaje de traje formal con corbata oscura.",
  p2: "Personaje con peinado elegante detrás de un abanico.",
  p3: "Personaje de cabello blanco con suéter clásico.",
  p4: "Personaje de cabello rizado con abrigo oscuro.",
  p5: "Personaje con aretes grandes y delantal.",
  p6: "Personaje con cabello afro, suéter y chaleco.",
  p7: "Personaje de cabello oscuro con blusa formal.",
  p8: "Personaje con gafas gruesas y bufanda.",
  p9: "Personaje con chaqueta universitaria y cabello despeinado.",
  p10: "Personaje con auriculares grandes.",
  p11: "Personaje con chaqueta de cuero y bigote espeso.",
  p12: "Personaje de cabello rizado oscuro con gabardina llamativa.",
  p13: "Personaje con gafas de lectura y sombrero elegante.",
  p14: "Personaje asomándose detrás de un periódico.",
  p15: "Personaje calvo con barba y cárdigan.",
  p16: "Personaje de cabello blanco con uniforme militar distinguido.",
  p17: "Personaje misterioso con abrigo largo.",
  p18: "Personaje con flequillo largo ocultando medio rostro.",
  p19: "Un gato.",
  p20: "Un personaje misterioso entre las sombras.",
};

export const badge = badge_img;
export const twitterIcon = twitter_icon;

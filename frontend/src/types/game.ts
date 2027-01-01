export enum PolicyType {
  LIBERAL = "LIBERAL",
  FASCIST = "FASCIST",
}

export enum Role {
  LIBERAL = "LIBERAL",
  FASCIST = "FASCIST",
  HITLER = "HITLER",
  INFILTRATOR = "INFILTRATOR",
}

export type PolicyCard = {
  id: string;
  type: PolicyType | string;
  title: string;
  description: string;
};

export type GameMode = "CLASSIC" | "EPIC";

export type CrisisType =
  | "NONE"
  | "OPEN_BALLOT"
  | "EMERGENCY_DRAW"
  | "TERM_AMNESTY"
  | "PRESS_LEAK";

export type RoundRecord = {
  round: number;
  president: string;
  chancellor?: string | null;
  enactedPolicy: PolicyCard;
  byChaos: boolean;
  votes: Record<string, boolean>;
  votesSecret?: boolean;
  yesCount?: number;
  noCount?: number;
  presidentDrawSize?: number;
  presidentClaim?: string | null;
  chancellorClaim?: string | null;
  contradiction: boolean;
};



import React, { useEffect, useState } from "react";

type HowToPlayModalProps = {
  open: boolean;
  onClose: () => void;
  isFirstVisit?: boolean;
};

type GuideTab = "goal" | "turn" | "table" | "mixed";

const TABS: { id: GuideTab; label: string }[] = [
  { id: "goal", label: "1. El objetivo" },
  { id: "turn", label: "2. Ejemplo de turno" },
  { id: "table", label: "3. Modo Mesa con PIN" },
  { id: "mixed", label: "4. Modo Mixto" },
];

export default function HowToPlayModal({
  open,
  onClose,
  isFirstVisit = false,
}: HowToPlayModalProps) {
  const [activeTab, setActiveTab] = useState<GuideTab>("goal");

  useEffect(() => {
    if (!open) return;
    const handleKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div
      className="privacy-curtain"
      role="dialog"
      aria-modal="true"
      aria-label="Cómo jugar El Dictador Secreto"
    >
      <div className="guide-modal">
        <div
          style={{
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
            gap: "12px",
            marginBottom: "12px",
          }}
        >
          <div>
            <h2 style={{ margin: 0 }}>¿Cómo jugar El Dictador Secreto?</h2>
            <p style={{ margin: "4px 0 0", opacity: 0.78, fontSize: "0.9rem" }}>
              Juego de deducción, política secreta y engaño para 1 a 10 jugadores
            </p>
          </div>
          <button
            type="button"
            className="btn-ghost"
            onClick={onClose}
            aria-label="Cerrar guía"
          >
            ✕
          </button>
        </div>

        <div className="guide-tabs" role="tablist">
          {TABS.map((tab) => (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={activeTab === tab.id}
              className={"guide-tab" + (activeTab === tab.id ? " active" : "")}
              onClick={() => setActiveTab(tab.id)}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="guide-body">
          {activeTab === "goal" && (
            <>
              <p>
                Cada jugador recibe en secreto una lealtad al comenzar la
                partida. Nadie sabe quién dice la verdad y quién miente para
                tomar el poder.
              </p>
              <div className="guide-step-grid">
                <div className="guide-role-card demo">
                  <h3>Demócratas (mayoría)</h3>
                  <p>
                    No saben quién es quién, pero son mayoría. Ganan si logran:
                  </p>
                  <ul>
                    <li>
                      Promulgar <strong>5 leyes democráticas</strong> (azules),
                      o
                    </li>
                    <li>
                      <strong>Ejecutar al Dictador Secreto</strong>.
                    </li>
                  </ul>
                </div>

                <div className="guide-role-card auth">
                  <h3>Autoritarios (minoría)</h3>
                  <p>
                    Se conocen entre sí y saben quién es el Dictador. Deben
                    sembrar desconfianza y ganar si:
                  </p>
                  <ul>
                    <li>
                      Promulgan <strong>6 leyes autoritarias</strong> (rojas), o
                    </li>
                    <li>
                      Eligen al <strong>Dictador como Canciller</strong> cuando
                      ya hay 3 o más leyes autoritarias.
                    </li>
                  </ul>
                </div>

                <div className="guide-role-card dictator">
                  <h3>Dictador Secreto aleatorio</h3>
                  <p>
                    En cada partida se elige al azar un dictador histórico:{" "}
                    <em>
                      Hitler, Pinochet, Trujillo, Somoza, Videla, Stroessner o
                      Porfirio Díaz
                    </em>
                    . Debe parecer un Demócrata confiable hasta llegar a
                    Canciller.
                  </p>
                </div>
              </div>
            </>
          )}

          {activeTab === "turn" && (
            <>
              <p>
                Así se vive un turno típico lleno de sospechas e intriga:
              </p>
              <div className="guide-step-grid">
                <div className="guide-example-box">
                  <strong>1. Nominación</strong>
                  <p>
                    <strong>María</strong> (Presidenta del turno) nomina a{" "}
                    <strong>Carlos</strong> como su candidato a Canciller.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>2. Votación secreta</strong>
                  <p>
                    Todos votan al mismo tiempo en secreto:{" "}
                    <strong>3 ¡SÍ! vs 2 ¡NO! → Gobierno aprobado.</strong> (Si
                    fallan 3 gobiernos seguidos, sale la ley superior del mazo.)
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>3. Sesión legislativa</strong>
                  <p>
                    <strong>María</strong> roba <strong>3 cartas</strong> en
                    secreto, descarta 1 y entrega 2 a <strong>Carlos</strong>.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>4. Promulgación e intriga</strong>
                  <p>
                    <strong>Carlos</strong> promulga 1 ley y explica qué pasó:{" "}
                    <em>
                      &ldquo;María dice que dio 1 Democrática y 1 Autoritaria,
                      pero salió Autoritaria: ¡uno de los dos miente!&rdquo;
                    </em>
                  </p>
                </div>
              </div>
            </>
          )}

          {activeTab === "table" && (
            <>
              <p>
                ¿Quieren jugar reunidos con <strong>un solo dispositivo</strong>{" "}
                (tablet, laptop o celular) sin que nadie vea las cartas de los
                demás? Usa el <strong>Modo Mesa con PIN</strong>:
              </p>
              <div className="guide-step-grid">
                <div className="guide-example-box">
                  <strong>1. Dispositivo al centro</strong>
                  <p>
                    Quien crea la sala coloca el dispositivo en el centro de la
                    mesa: muestra el tablero público, leyes y estado sin revelar
                    ningún secreto.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>2. PIN personal de 4 dígitos</strong>
                  <p>
                    Cada jugador que no usa su propio celular se agrega en la
                    mesa eligiendo nombre, retrato y un{" "}
                    <strong>PIN numérico secreto de 4 dígitos</strong>.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>3. Levanta, desbloquea y juega</strong>
                  <p>
                    Cuando te toque actuar (ver tu rol, votar o elegir leyes),
                    toca tu nombre, levanta el dispositivo, escribe tu PIN y haz
                    tu jugada privada.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>4. Oculta y devuelve a la mesa</strong>
                  <p>
                    Al terminar (o pulsando{" "}
                    <strong>&ldquo;Ocultar y devolver a la mesa&rdquo;</strong>
                    ), la pantalla se bloquea al instante y vuelve al tablero
                    público.
                  </p>
                </div>
              </div>
            </>
          )}

          {activeTab === "mixed" && (
            <>
              <p>
                No hace falta elegir entre todos en un celular o todos por
                separado: el juego soporta <strong>Modo Mixto</strong> en tiempo
                real.
              </p>
              <div className="guide-step-grid">
                <div className="guide-example-box">
                  <strong>Celulares + Mesa juntos</strong>
                  <p>
                    Quienes sí tengan celular escanean el{" "}
                    <strong>código QR</strong> en la sala o ingresan el{" "}
                    <strong>código de 4 letras</strong> y reciben sus cartas y
                    votos directamente en su propia pantalla.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>Jugadores sin celular</strong>
                  <p>
                    Quienes prefieran no sacar el teléfono juegan con su{" "}
                    <strong>PIN de 4 dígitos</strong> en el dispositivo del
                    centro de la mesa, en la misma partida.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>Bots históricos de Latinoamérica</strong>
                  <p>
                    ¿Son menos de 5 personas? Puedes iniciar desde{" "}
                    <strong>1 jugador</strong>: los lugares restantes hasta 5 se
                    llenan automáticamente con bots (
                    <em>Bolívar, Juárez, San Martín, Martí</em> y más).
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>Reconexión de 15 minutos</strong>
                  <p>
                    Si alguien cierra el navegador por accidente, su asiento y
                    la partida se guardan por <strong>15 minutos</strong> para
                    retomar exactamente donde quedaron.
                  </p>
                </div>
              </div>
            </>
          )}
        </div>

        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            gap: "12px",
            marginTop: "16px",
            flexWrap: "wrap",
          }}
        >
          <span style={{ fontSize: "0.85rem", opacity: 0.72 }}>
            Siempre puedes volver a abrir esta guía con el botón{" "}
            <strong>? Cómo jugar</strong>.
          </span>
          <div style={{ display: "flex", gap: "8px" }}>
            {activeTab !== "mixed" && (
              <button
                type="button"
                className="btn-secondary"
                onClick={() => {
                  const idx = TABS.findIndex((t) => t.id === activeTab);
                  if (idx >= 0 && idx < TABS.length - 1) {
                    setActiveTab(TABS[idx + 1].id);
                  }
                }}
              >
                Siguiente paso →
              </button>
            )}
            <button type="button" className="btn-primary" onClick={onClose}>
              {isFirstVisit ? "¡Entendido, a jugar!" : "Cerrar"}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

import React, { useEffect, useState } from "react";

type HowToPlayModalProps = {
  open: boolean;
  onClose: () => void;
  isFirstVisit?: boolean;
};

type GuideTab = "goal" | "epic" | "turn" | "table" | "mixed";

const TABS: { id: GuideTab; label: string }[] = [
  { id: "goal", label: "1. Objetivo" },
  { id: "epic", label: "2. Modo Épico y Leyes" },
  { id: "turn", label: "3. Turno y Actas" },
  { id: "table", label: "4. Mesa con PIN" },
  { id: "mixed", label: "5. Modo Mixto" },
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
              Deducción, decretos morales y engaño para 1 a 10 jugadores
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
                llevar a <strong>Hitler</strong> al poder.
              </p>
              <div className="guide-step-grid">
                <div className="guide-role-card demo">
                  <h3>Demócratas (mayoría)</h3>
                  <p>
                    No saben quién es quién, pero son mayoría. Ganan si logran:
                  </p>
                  <ul>
                    <li>
                      Promulgar <strong>5 leyes azules</strong> (Clásico) o{" "}
                      <strong>7 azules</strong> (Épico), o
                    </li>
                    <li>
                      <strong>Ejecutar a Hitler</strong>.
                    </li>
                  </ul>
                </div>

                <div className="guide-role-card auth">
                  <h3>Autoritarios (minoría)</h3>
                  <p>
                    Se conocen entre sí y saben quién es Hitler. Siembran
                    desconfianza y ganan si:
                  </p>
                  <ul>
                    <li>
                      Promulgan <strong>6 leyes rojas</strong> (Clásico) o{" "}
                      <strong>8 rojas</strong> (Épico), o
                    </li>
                    <li>
                      Eligen a <strong>Hitler como Canciller</strong> en Zona
                      Hitler (desde 3 rojas en Clásico o 5 rojas en Épico).
                    </li>
                  </ul>
                </div>

                <div className="guide-role-card dictator">
                  <h3>El Dictador Secreto: Hitler</h3>
                  <p>
                    En toda partida el dictador secreto es{" "}
                    <strong>Hitler</strong>. Debe parecer un Demócrata confiable
                    hasta llegar a Canciller. En <strong>Modo Épico</strong>{" "}
                    (y en Clásico de 7+ jugadores), Hitler no sabe quiénes son
                    sus aliados autoritarios.
                  </p>
                </div>
              </div>
            </>
          )}

          {activeTab === "epic" && (
            <>
              <p>
                Elige entre <strong>Modo Clásico</strong> (~15–25 min) o{" "}
                <strong>Épico: Conspiración</strong> (~35–55 min), ambos con{" "}
                <strong>Leyes Morales legibles</strong> y{" "}
                <strong>Juego Guiado</strong> interactivo:
              </p>
              <div className="guide-step-grid">
                <div className="guide-example-box">
                  <strong>📜 Leyes Morales con dilema</strong>
                  <p>
                    Cada carta es un decreto real en español: beneficios
                    sociales en azul o medidas autoritarias con peso moral en
                    rojo. Toca <strong>&ldquo;Leer decreto&rdquo;</strong> si
                    deseas leer el texto completo, o toca cualquier ley del
                    tablero para reabrirla.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>🛡️ Poderes Azules y Rojos (5+ jug.)</strong>
                  <p>
                    En <strong>Modo Épico</strong> (7 Azules / 8 Rojas) todos
                    los poderes están activos desde 5 jugadores: los Demócratas
                    desbloquean <strong>🔍 Auditoría Pública</strong> (3.ª azul)
                    y <strong>🛡️ Escudo Constitucional</strong> (5.ª azul), y la
                    5.ª roja activa <strong>🚫 Inhabilitar Canciller</strong>.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>⚡ Crisis Parlamentarias</strong>
                  <p>
                    Cuando el Caos llega a 2/3 o a mitad de partida se dispara
                    una crisis por 1 ronda: <strong>📢 Voto Abierto</strong>,{" "}
                    <strong>⚡ Debate de Emergencia</strong> (roba 4 cartas),{" "}
                    <strong>🕊️ Amnistía de Mandato</strong> o{" "}
                    <strong>📰 Filtración de Prensa</strong>.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>🧭 Juego Guiado automático</strong>
                  <p>
                    En Modo Épico se activa automáticamente la{" "}
                    <strong>Guía interactiva</strong> (🧭), que explica cada
                    mecánica justo la primera vez que aparece. Puedes encenderla
                    o apagarla en cualquier momento desde la barra superior.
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
                  <strong>1. Nominación y Votación</strong>
                  <p>
                    El Presidente nomina a un Canciller y todos votan{" "}
                    <strong>¡SÍ!</strong> o <strong>¡NO!</strong>. Si fallan 3
                    elecciones seguidas (Caos 3/3), sale la carta superior del
                    mazo.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>2. Sesión legislativa</strong>
                  <p>
                    El Presidente roba <strong>3 cartas</strong> (4 en Debate de
                    Emergencia), descarta hasta dejar 2 y se las pasa al
                    Canciller, quien promulga 1 ley al tablero.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>3. Libro de Actas y Contradicciones</strong>
                  <p>
                    Al terminar la legislación, Presidente y Canciller pueden
                    declarar en 1 toque qué cartas vieron. Si las versiones no
                    cuadran, el <strong>📜 Libro de Actas</strong> marca{" "}
                    <strong>⚠️ Contradicción</strong> automáticamente.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>4. Poderes Presidenciales</strong>
                  <p>
                    Algunas leyes desbloquean poderes inmediatos (Investigar,
                    Espiar, Elección Especial, Inhabilitar, Ejecutar, Auditoría
                    o Escudo) antes de pasar la presidencia.
                  </p>
                </div>
              </div>
            </>
          )}

          {activeTab === "table" && (
            <>
              <p>
                ¿Quieren jugar reunidos con <strong>un solo dispositivo</strong>{" "}
                (iPad, tablet o laptop) sin que nadie vea las cartas de los
                demás? Usa el <strong>Modo Mesa con PIN</strong>:
              </p>
              <div className="guide-step-grid">
                <div className="guide-example-box">
                  <strong>1. Dispositivo al centro</strong>
                  <p>
                    Quien crea la sala coloca el dispositivo en el centro de la
                    mesa: muestra el tablero público compacto sin revelar ningún
                    secreto.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>2. Registro rápido con PIN</strong>
                  <p>
                    Agrega jugadores locales en segundos usando{" "}
                    <strong>&ldquo;Guardar y agregar otro&rdquo;</strong>; cada
                    persona elige nombre, retrato y su{" "}
                    <strong>PIN secreto de 4 dígitos</strong>.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>3. Levanta, desbloquea y juega</strong>
                  <p>
                    Cuando te toque actuar, toca tu nombre, levanta el
                    dispositivo, escribe tu PIN y realiza tu jugada privada.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>4. Auto-bloqueo instantáneo</strong>
                  <p>
                    Al terminar (o tras 30s de inactividad), la pantalla se
                    bloquea al instante y vuelve al tablero público.
                  </p>
                </div>
              </div>
            </>
          )}

          {activeTab === "mixed" && (
            <>
              <p>
                El juego soporta <strong>Modo Mixto</strong> en tiempo real:
                combinación libre de mesa compartida y celulares individuales.
              </p>
              <div className="guide-step-grid">
                <div className="guide-example-box">
                  <strong>Celulares + Mesa juntos</strong>
                  <p>
                    Quienes tengan celular escanean el{" "}
                    <strong>código QR</strong> o ingresan el código de 4 letras
                    para recibir sus cartas en su propia pantalla.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>Jugadores sin celular</strong>
                  <p>
                    Quienes prefieran jugar en el centro de mesa usan su{" "}
                    <strong>PIN de 4 dígitos</strong> dentro de la misma
                    partida.
                  </p>
                </div>
                <div className="guide-example-box">
                  <strong>Bots históricos de Latinoamérica</strong>
                  <p>
                    ¿Son menos de 5 personas? Puedes iniciar desde{" "}
                    <strong>1 jugador</strong>: los espacios faltantes hasta 5
                    se completan automáticamente con bots (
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
            Siempre puedes reabrir esta guía con el botón <strong>?</strong>.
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


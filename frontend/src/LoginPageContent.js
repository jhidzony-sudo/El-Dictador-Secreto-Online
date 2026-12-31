import React, {Component} from "react";
import ReactGA from "react-ga";
import "./LoginPageContent.css";
import "./util/CustomAliceCarousel.css";


class LoginPageContent extends Component {

    onClickAbout = () => {
        ReactGA.event({
            category: "Clicked About",
            action: "User clicked the link for the about page."
        });
    };

    onClickGameWebsite = () => {
        ReactGA.event({
            category: "Clicked Game Website",
            action: "User clicked the link for the board game website."
        });
    };

    render() {
        let handleDragStart = (e) => e.preventDefault();
        let items = [
            <img id={"login-page-gif"} src={'https://i.postimg.cc/zvnLRbqq/place-policy.gif'} onDragStart={handleDragStart} alt={"Una ley siendo colocada en el tablero."}/>,
            <img id={"login-page-gif"} src={'https://i.postimg.cc/Wbvqcn7z/show-policy.gif'} onDragStart={handleDragStart} alt={"Una carpeta animada revelando una ley."}/>,
            <img id={"login-page-gif"} src={'https://i.postimg.cc/cCNCZxw2/show-votes.gif'} onDragStart={handleDragStart} alt={"Una animación mostrando todos los votos emitidos."}/>
        ];
        return (
            <>
                <div id={"#login-page-description-container"}>
                    <div id={"login-page-description-text-container"}>
                        <h2 id={"login-page-description-text-header"}>¿Qué es El Dictador Secreto?</h2>
                        <p id={"login-page-description-text"}>
                            El Dictador Secreto es una adaptación en español de Secret Hitler Online,
                            reimaginada con temática de personajes históricos y políticos de Latinoamérica.
                            Admite hasta 10 jugadores, con arte y animaciones fluidas y toda la intriga,
                            el engaño y la estrategia del juego de mesa original.<br/><br/>¡Juega gratis en tu navegador y sin anuncios!
                            <br/><br/>
                        </p>
                    </div>
                    <div id={"login-page-gif-container"}>
                        {items}
                    </div>
                    <div id={"login-page-description-text-container"}>
                        <p id={"login-page-description-text"}>
                            <br/>
                            Este proyecto es de código abierto bajo licencia CC BY-NC-SA 4.0.
                            Puedes ver el código de esta adaptación en <a
                                href={"https://github.com/jhidzony-sudo/El-Dictador-Secreto-Online"}
                                rel="noreferrer"
                                target={"_blank"} onClick={this.onClickAbout}>
                                    GitHub
                            </a>.
                            <br/><br/>
                            Adaptado del proyecto original <a href={"https://github.com/ShrimpCryptid/Secret-Hitler-Online/"} target={"_blank"} rel="noreferrer" onClick={this.onClickAbout}>
                                Secret Hitler Online
                            </a> por ShrimpCryptid (© 2020-2023), basado en el juego de mesa <a href={"https://secrethitler.com"} target={"_blank"} rel="noreferrer" onClick={this.onClickGameWebsite}>
                                Secret Hitler
                            </a> de Goat, Wolf, & Cabbage (© 2016-2020).
                            <br/><br/>
                            ¿Encontraste un error o tienes una sugerencia? Repórtalo en la <a href={"https://github.com/jhidzony-sudo/El-Dictador-Secreto-Online/issues"}
                                                                                             rel="noreferrer"
                                                                                             target={"_blank"}>página de Issues</a>.
                        </p>
                        <br/>
                    </div>

                </div>
            </>
        );
    }

}

/*
<div id={"login-page-carousel-container"}>
                        <AliceCarousel mouseTracking items={items} />
                    </div>
 */

LoginPageContent.propTypes = {
};

export default LoginPageContent;
import React, {Component} from 'react';
import PropTypes from "prop-types";
import ButtonPrompt from "./ButtonPrompt";

import ETBoard from '../assets/board-election-tracker.png';
import ETToken from '../assets/board-tracker.png';

import './ElectionTrackerAlert.css';

class ElectionTrackerAlert extends Component {

    constructor(props) {
        super(props);
        let initialPos = "et-position-" + (this.props.trackerPosition - 1);
        let moveClass = "et-moveto-" + (this.props.trackerPosition);
        this.state = {
            trackerClass: initialPos
        };
        setTimeout(()=>this.setState({trackerClass:moveClass}), 500);
    }

    render() {
        return (
            <ButtonPrompt
                label={"LEGISLATURA FALLIDA"}
                renderHeader={() => {
                    return (<>
                            <p className={"left-align"}>
                                El contador de elecciones avanza 1 cada vez que un gobierno no logra
                                (o se niega a) aprobar una ley, y se reinicia cada vez que se promulga una ley.
                            </p>
                            <p className={"left-align highlight"}>
                                Cuando el contador llega a 3, la ley superior del mazo se promulga al instante.
                                No se activan poderes presidenciales y todos los límites de mandato se reinician.
                            </p>
                        </>);
                }}
                buttonText={"ENTENDIDO"}
                buttonOnClick={this.props.closeAlert}
            >
                <div id={"election-tracker-container"}>
                    <img id="election-tracker-board"
                         src={ETBoard}
                         alt={"Tablero del contador de elecciones con cuatro espacios."}
                    />
                    <img id="election-tracker-token"
                         className={this.state.trackerClass}
                         src={ETToken}
                         alt={"Ficha del contador de elecciones en la posición " + this.props.trackerPosition + " de 3."}
                     />
                </div>
            </ButtonPrompt>
        )
    }
}

ElectionTrackerAlert.propTypes = {
    trackerPosition: PropTypes.number.isRequired,
    closeAlert: PropTypes.func.isRequired,
};

export default ElectionTrackerAlert;
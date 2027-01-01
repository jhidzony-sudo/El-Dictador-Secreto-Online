import React from "react";
import { Helmet } from "react-helmet";

export default function HelmetMetaData(props) {
	let location = "/";
	let currentUrl = "https://github.com/jhidzony-sudo/El-Dictador-Secreto-Online" + location; // location.pathname
	let quote = props.quote !== undefined ? props.quote : "";
	let title = props.title !== undefined ? props.title : "El Dictador Secreto Online";
	let image =
		props.image !== undefined
			? props.image
			: "https://live.staticflickr.com/65535/49904192417_3bf847b3f9_w.jpg";
	let description =
		props.description !== undefined
			? props.description
			: "El Dictador Secreto Online es un juego gratuito de identidad oculta para hasta 10 jugadores con Modo Clásico y Épico: Conspiración, Leyes Morales, Modo Mesa con PIN y bots históricos de Latinoamérica. " +
			  "Juega gratis en tu navegador, sin anuncios. ¿Podrás descubrir y detener a Hitler?";
	let hashtag =
		props.hashtag !== undefined ? props.hashtag : "#ElDictadorSecreto";
	return (
		<Helmet>
			<title>{title}</title>
			<meta charSet="utf-8" />
			<link rel="icon" href="favicon.ico" />
			<meta name="csrf_token" content="" />
			<meta property="type" content="website" />
			<meta property="url" content={currentUrl} />
			<meta
				name="viewport"
				content="width=device-width, initial-scale=1, shrink-to-fit=no"
			/>
			<meta name="msapplication-TileColor" content="#e05b2b" />
			<meta name="msapplication-TileImage" content="favicon.ico" />
			<meta name="theme-color" content="#e05b2b" />
			<meta name="_token" content="" />
			<meta property="title" content={title} />
			<meta property="quote" content={quote} />
			<meta name="description" content={description} />
			<meta property="image" content={image} />
			<meta property="og:type" content="website" />
			<meta property="og:title" content={title} />
			<meta property="og:quote" content={quote} />
			<meta property="og:hashtag" content={hashtag} />
			<meta property="og:image" content={image} />
			<meta content="image/*" property="og:image:type" />
			<meta property="og:url" content={currentUrl} />
			<meta property="og:site_name" content="El Dictador Secreto Online" />
			<meta property="og:description" content={description} />
			<meta
				name="keywords"
				content="El Dictador Secreto, Secret Hitler, juego de mesa, identidad oculta, gratis, en línea, Latinoamérica, español"
			/>
		</Helmet>
	);
}

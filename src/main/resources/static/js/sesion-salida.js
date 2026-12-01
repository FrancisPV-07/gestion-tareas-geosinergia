/* Confirmación global del POST de cierre de sesión. */
(() => {
    'use strict';
    const iniciar = () => {
        const forms = [...document.querySelectorAll('form[data-confirmar-logout]')];
        if (!forms.length) return;
        let destino = null;
        let origen = null;
        let enviando = false;
        const dialogo = document.createElement('dialog');
        dialogo.id = 'geoModalCerrarSesion';
        dialogo.className = 'geo-salida-modal geo-logout-modal';
        dialogo.setAttribute('aria-labelledby', 'geoLogoutTitulo');
        dialogo.setAttribute('aria-describedby', 'geoLogoutPregunta');
        dialogo.innerHTML = `
            <div class="geo-salida-cabecera">
                <div class="geo-salida-icono" aria-hidden="true">
                    <svg data-logout-normal viewBox="0 0 24 24"><path d="M10 17l5-5-5-5m5 5H3M15 3h5a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1h-5"/></svg>
                    <svg data-logout-pendiente viewBox="0 0 24 24" hidden><path d="M10.3 4.3 2.7 18a1.5 1.5 0 0 0 1.3 2.2h16a1.5 1.5 0 0 0 1.3-2.2L13.7 4.3a2 2 0 0 0-3.4 0ZM12 9v4m0 3h.01"/></svg>
                </div>
                <div class="geo-salida-titulos">
                    <h2 id="geoLogoutTitulo">Confirmar cierre de sesión</h2>
                    <p id="geoLogoutSubtitulo">Gestión de sesión</p>
                </div>
                <button type="button" class="geo-salida-cerrar" aria-label="Cerrar confirmación" data-logout-volver>
                    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"/></svg>
                </button>
            </div>
            <div class="geo-salida-cuerpo">
                <p id="geoLogoutPregunta"></p>
                <div class="geo-salida-aviso">
                    <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 11v5m0-9h.01"/></svg>
                    <p id="geoLogoutAviso"></p>
                </div>
            </div>
            <div class="geo-salida-acciones">
                <button type="button" class="geo-salida-volver" data-logout-volver autofocus>Volver</button>
                <button type="button" class="geo-salida-confirmar" data-logout-confirmar>
                    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M10 17l5-5-5-5m5 5H3M15 3h5a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1h-5"/></svg>
                    Cerrar sesión
                </button>
            </div>`;
        document.body.appendChild(dialogo);
        const confirmar = dialogo.querySelector('[data-logout-confirmar]');
        const proteccion = () => window.GeoCambiosPendientes;
        const preparar = () => {
            const pendientes = !!proteccion()?.hayCambios();
            dialogo.classList.toggle('geo-logout-con-cambios', pendientes);
            dialogo.querySelector('[data-logout-normal]').toggleAttribute('hidden', pendientes);
            dialogo.querySelector('[data-logout-pendiente]').toggleAttribute('hidden', !pendientes);
            dialogo.querySelector('#geoLogoutSubtitulo').textContent = pendientes
                ? 'Cambios pendientes de guardar' : 'Gestión de sesión';
            dialogo.querySelector('#geoLogoutPregunta').textContent = pendientes
                ? '¿Deseas cerrar sesión sin guardar los cambios realizados?'
                : '¿Estás seguro de que deseas cerrar sesión?';
            dialogo.querySelector('#geoLogoutAviso').textContent = pendientes
                ? 'Los cambios pendientes se perderán al cerrar sesión.'
                : 'Para acceder nuevamente al sistema, deberás iniciar sesión.';
        };
        forms.forEach(form => form.addEventListener('submit', evento => {
            if (evento.defaultPrevented) return;
            evento.preventDefault();
            if (enviando || dialogo.open) return;
            destino = form;
            origen = evento.submitter || document.activeElement;
            preparar();
            dialogo.showModal();
        }));
        dialogo.querySelectorAll('[data-logout-volver]').forEach(boton =>
            boton.addEventListener('click', () => dialogo.close()));
        dialogo.addEventListener('close', () => {
            if (enviando) return;
            destino = null;
            if (origen?.isConnected) origen.focus();
            origen = null;
        });
        confirmar.addEventListener('click', () => {
            if (enviando || !destino) return;
            const form = destino;
            enviando = true;
            confirmar.disabled = true;
            proteccion()?.permitirSalida();
            // Enviar el formulario POST original con su token CSRF de Thymeleaf.
            // Los botones de logout no tienen name/value; no se requiere submitter.
            // El envío nativo evita volver a disparar la confirmación.
            try {
                HTMLFormElement.prototype.submit.call(form);
                dialogo.close();
            } catch (error) {
                enviando = false;
                confirmar.disabled = false;
                proteccion()?.reactivar();
                console.error('No se pudo enviar el cierre de sesión.', error);
                if (!dialogo.open) dialogo.showModal();
            }
        });
        window.addEventListener('pageshow', () => {
            enviando = false;
            confirmar.disabled = false;
            destino = null;
            origen = null;
            if (dialogo.open) dialogo.close();
        });
    };
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', iniciar, { once: true });
    } else iniciar();
})();

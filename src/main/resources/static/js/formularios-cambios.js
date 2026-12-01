// Utilidad compartida: estado de cambios respecto a los valores persistidos.
// Cada pantalla define sus campos y reglas; esta utilidad solo compara y presenta.
(() => {
    const normalizar = valor => String(valor ?? '').replace(/\r\n?/g, '\n').trim();
    const clave = valores => JSON.stringify(valores.map(normalizar));

    window.GeoFormCambios = {
        crear({ formulario, boton, estado, originales, leerActuales }) {
            const inicial = clave(originales);
            let enviando = false;
            const texto = estado.querySelector('[data-texto-cambios]');
            const sinCambios = estado.querySelector('[data-icono-sin-cambios]');
            const conCambios = estado.querySelector('[data-icono-con-cambios]');
            boton.classList.add('geo-form-guardar');

            function actualizar() {
                const modificado = clave(leerActuales()) !== inicial;
                boton.disabled = enviando || !modificado;
                estado.dataset.modificado = String(modificado);
                texto.textContent = modificado
                    ? 'Existen cambios pendientes de guardar.'
                    : 'No se han realizado cambios.';
                sinCambios.hidden = modificado;
                conCambios.hidden = !modificado;
                return modificado;
            }
            formulario.addEventListener('input', actualizar);
            formulario.addEventListener('change', actualizar);
            formulario.addEventListener('reset', () => queueMicrotask(actualizar));
            // Restablecer el estado al regresar mediante el historial del navegador.
            window.addEventListener('pageshow', () => {
                enviando = false;
                actualizar();
            });
            actualizar();
            return {
                actualizar,
                iniciarEnvio() { enviando = true; actualizar(); }
            };
        }
    };
})();

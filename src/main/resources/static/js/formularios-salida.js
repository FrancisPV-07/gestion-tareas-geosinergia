/* Protección de borradores: reutiliza la detección de las pantallas de edición. */
(() => {
    'use strict';

    const iniciar = () => {
        const formularios = new Map();
        let salidaAutorizada = false;
        let formularioEnviado = null;
        let destino = null;
        let origen = null;
        let modal = null;

        const valor = (formulario, nombre) => {
            const campo = formulario.elements.namedItem(nombre);
            return String(campo?.value ?? '');
        };
        const texto = (formulario, nombre) => valor(formulario, nombre).trim();
        const agregar = (id, modificado) => {
            const formulario = document.getElementById(id);
            if (formulario instanceof HTMLFormElement) {
                formularios.set(formulario, () => modificado(formulario));
            }
        };

        // En altas se protege también el contenido devuelto tras un error del servidor.
        agregar('formRegistroTarea', f => ['titulo', 'descripcion'].some(n => texto(f, n)));
        agregar('formAsignacionTarea', f => {
            const tareaFijada = valor(f, 'tareaFijada') === 'true';
            return (!tareaFijada && !!texto(f, 'idTarea')) ||
                ['idResponsable', 'idPrioridad', 'fechaLimite'].some(n => texto(f, n));
        });
        agregar('collaboratorForm', f => {
            const correoLocal = f.querySelector('#correoLocal');
            return !!correoLocal?.value.trim() ||
                ['nombres', 'apellidos', 'correo', 'cargo'].some(n => texto(f, n)) ||
                !!valor(f, 'password') || !!valor(f, 'confirmarPassword');
        });
        agregar('formNuevaObservacion', f => !!texto(f, 'contenido'));
        // GeoFormCambios compara con el estado persistido y respeta los campos condicionales.
        agregar('formEdicionTarea', () =>
            document.getElementById('estadoCambiosEdicion')?.dataset.modificado === 'true');
        agregar('collaboratorEditForm', () =>
            document.getElementById('estadoCambiosColaborador')?.dataset.modificado === 'true');

        if (!formularios.size) return;

        const hayCambios = () => [...formularios].some(([f, modificado]) =>
            f !== formularioEnviado && modificado());

        function avisoNavegador(evento) {
            if (salidaAutorizada || !hayCambios()) return;
            evento.preventDefault();
            evento.returnValue = '';
        }

        // Activar el listener solo cuando sea necesario. No guardar datos ni contraseñas.
        let avisoActivo = false;
        function sincronizarAviso() {
            const necesario = !salidaAutorizada && hayCambios();
            if (necesario === avisoActivo) return;
            avisoActivo = necesario;
            if (necesario) window.addEventListener('beforeunload', avisoNavegador);
            else window.removeEventListener('beforeunload', avisoNavegador);
        }

        // Escuchar después de los manejadores propios de los formularios.
        window.addEventListener('input', sincronizarAviso);
        window.addEventListener('change', sincronizarAviso);
        window.addEventListener('reset', () => queueMicrotask(sincronizarAviso));
        window.addEventListener('submit', evento => {
            // Los modales de guardado cancelan el primer submit; solo el POST autorizado se excluye.
            if (formularios.has(evento.target) && !evento.defaultPrevented) {
                formularioEnviado = evento.target;
            }
            sincronizarAviso();
        });

        function crearModal() {
            if (modal) return modal;
            modal = document.createElement('dialog');
            modal.id = 'geoModalCambiosPendientes';
            modal.className = 'geo-salida-modal';
            modal.setAttribute('aria-labelledby', 'geoSalidaTitulo');
            modal.setAttribute('aria-describedby', 'geoSalidaPregunta');
            // Marcado constante: no interpolar contenido de formularios ni URLs.
            modal.innerHTML = `
                <div class="geo-salida-cabecera">
                    <div class="geo-salida-icono" aria-hidden="true">
                        <svg viewBox="0 0 24 24"><path d="M10.3 4.3 2.7 18a1.5 1.5 0 0 0 1.3 2.2h16a1.5 1.5 0 0 0 1.3-2.2L13.7 4.3a2 2 0 0 0-3.4 0ZM12 9v4m0 3h.01"/></svg>
                    </div>
                    <div class="geo-salida-titulos">
                        <h2 id="geoSalidaTitulo">Cambios sin guardar</h2>
                        <p>Confirmación de navegación</p>
                    </div>
                    <button type="button" class="geo-salida-cerrar" aria-label="Cerrar advertencia" data-seguir>
                        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"/></svg>
                    </button>
                </div>
                <div class="geo-salida-cuerpo">
                    <p id="geoSalidaPregunta">¿Deseas salir sin guardar los cambios realizados?</p>
                    <div class="geo-salida-aviso">
                        <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 11v5m0-9h.01"/></svg>
                        <p>Si abandonas esta página, los cambios pendientes se perderán.</p>
                    </div>
                </div>
                <div class="geo-salida-acciones">
                    <button type="button" class="geo-salida-volver" data-seguir autofocus>Seguir editando</button>
                    <button type="button" class="geo-salida-confirmar" data-salir>
                        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M10 17l5-5-5-5m5 5H3M15 3h5a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1h-5"/></svg>
                        Salir sin guardar
                    </button>
                </div>`;
            document.body.appendChild(modal);
            modal.querySelectorAll('[data-seguir]').forEach(b =>
                b.addEventListener('click', () => modal.close()));
            modal.addEventListener('close', () => {
                destino = null;
                if (!salidaAutorizada && origen?.isConnected) origen.focus();
                origen = null;
            });
            modal.querySelector('[data-salir]').addEventListener('click', () => {
                if (!destino) return;
                const url = destino;
                salidaAutorizada = true;
                sincronizarAviso();
                modal.close();
                window.location.assign(url);
            });
            return modal;
        }

        window.addEventListener('click', evento => {
            if (evento.defaultPrevented || salidaAutorizada || !hayCambios() ||
                evento.button !== 0 || evento.ctrlKey || evento.metaKey ||
                evento.altKey || evento.shiftKey) return;
            const enlace = evento.target instanceof Element ? evento.target.closest('a[href]') : null;
            if (!enlace || enlace.hasAttribute('download')) return;
            const target = (enlace.getAttribute('target') || '').toLowerCase();
            if (target && target !== '_self') return;
            const href = enlace.getAttribute('href');
            if (!href || href.startsWith('#')) return;
            const url = new URL(enlace.href, window.location.href);
            if (!['http:', 'https:'].includes(url.protocol) || url.origin !== window.location.origin) return;
            // No advertir por anclas dentro de la misma página.
            if (url.pathname === location.pathname && url.search === location.search && url.hash) return;
            evento.preventDefault();
            const dialogo = crearModal();
            if (dialogo.open) return;
            destino = url.href;
            origen = enlace;
            dialogo.showModal();
        });

        window.addEventListener('pageshow', () => {
            salidaAutorizada = false;
            formularioEnviado = null;
            if (modal?.open) modal.close();
            queueMicrotask(sincronizarAviso);
        });

        // Punto de integración para una futura confirmación de cierre de sesión.
        window.GeoCambiosPendientes = {
            hayCambios,
            permitirSalida() { salidaAutorizada = true; sincronizarAviso(); },
            reactivar() { salidaAutorizada = false; sincronizarAviso(); }
        };
        sincronizarAviso();
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', iniciar, { once: true });
    } else {
        iniciar();
    }
})();

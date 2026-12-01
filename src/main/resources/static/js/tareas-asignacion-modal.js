/* Confirmacion de asignacion: el primer submit se cancela, el segundo conserva el POST original. */
(() => {
    'use strict';
    const iniciar = () => {
        const form = document.getElementById('formAsignacionTarea');
        const modal = document.getElementById('modalConfirmarAsignacion');
        if (!form || !modal) return;
        const confirmar = document.getElementById('confirmarAsignacion');
        const asignar = form.querySelector('button[type="submit"]');
        const campo = nombre => form.elements.namedItem(nombre);
        const seleccionado = nombre => campo(nombre)?.selectedOptions?.[0];
        const etiqueta = nombre => seleccionado(nombre)?.textContent.trim() || '';
        const escribir = (id, texto) => { document.getElementById(id).textContent = texto; };
        let autorizado = false;
        let enviando = false;
        let submitter = asignar;

        const datosCompletos = () => ['idTarea', 'idResponsable', 'idPrioridad', 'fechaLimite']
            .every(nombre => String(campo(nombre)?.value ?? '').trim().length > 0);

        function prepararResumen() {
            const fija = document.getElementById('tareaSeleccionada');
            const opcion = seleccionado('idTarea');
            const fuente = fija || opcion;
            const id = campo('idTarea').value;
            const tituloCompleto = fuente?.textContent.trim() || '';
            const prefijo = `#${id} - `;
            escribir('resumenAsignacionId', `Tarea #${id}`);
            escribir('resumenAsignacionTitulo', tituloCompleto.startsWith(prefijo)
                ? tituloCompleto.slice(prefijo.length) : tituloCompleto);
            escribir('resumenAsignacionDescripcion', fuente?.dataset.descripcion || 'Sin descripción disponible.');
            escribir('resumenAsignacionEstado', fuente?.dataset.estado || 'Pendiente');
            escribir('resumenAsignacionResponsable', etiqueta('idResponsable'));
            const prioridad = etiqueta('idPrioridad');
            escribir('resumenAsignacionPrioridad', prioridad);
            document.getElementById('resumenAsignacionPrioridad').dataset.prioridad = prioridad.toLowerCase();
            const fecha = campo('fechaLimite').value;
            escribir('resumenAsignacionFecha', /^\d{4}-\d{2}-\d{2}$/.test(fecha)
                ? fecha.split('-').reverse().join('/') : fecha);
        }

        form.addEventListener('submit', evento => {
            // Este listener se registra despues del calendario y de los controles existentes.
            if (evento.defaultPrevented) return;
            if (enviando || asignar?.disabled) { evento.preventDefault(); return; }
            if (!datosCompletos()) { evento.preventDefault(); form.reportValidity(); return; }
            if (autorizado) {
                enviando = true;
                confirmar.disabled = true;
                // El protector de borradores observa este submit no cancelado en window.
                queueMicrotask(() => {
                    if (evento.defaultPrevented) { enviando = false; confirmar.disabled = false; }
                });
                return;
            }
            evento.preventDefault();
            if (modal.open) return;
            submitter = evento.submitter || asignar;
            prepararResumen();
            modal.showModal();
        });
        modal.querySelectorAll('[data-cerrar-asignacion]').forEach(boton =>
            boton.addEventListener('click', () => modal.close()));
        confirmar.addEventListener('click', () => {
            if (!modal.open || enviando) return;
            modal.close();
            autorizado = true;
            try {
                if (submitter && !submitter.disabled) form.requestSubmit(submitter);
                else form.requestSubmit();
            } finally { autorizado = false; }
        });
        window.addEventListener('pageshow', () => {
            autorizado = false;
            enviando = false;
            confirmar.disabled = false;
            if (modal.open) modal.close();
        });
    };
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', iniciar, { once: true });
    } else iniciar();
})();

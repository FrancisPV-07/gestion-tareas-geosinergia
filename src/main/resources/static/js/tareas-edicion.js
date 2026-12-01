// HU-06: sincronizar campos condicionales con los controles compartidos.
document.addEventListener('DOMContentLoaded', () => {
    const accion = document.getElementById('accionResponsable');
    if (!accion || accion.tagName !== 'SELECT') return;

    const planificacion = document.getElementById('camposPlanificacion');
    const prioridad = document.getElementById('idPrioridad');
    const fecha = document.getElementById('fechaLimite');
    const botonCalendario = document.getElementById('abrirCalendario');
    const avisoFecha = document.getElementById('fechaLimiteErrorCliente');
    const grupoResponsable = document.getElementById('grupoNuevoResponsable');
    const nuevoResponsable = document.getElementById('idNuevoResponsable');
    const grupoMotivo = document.getElementById('grupoMotivo');
    const motivo = document.getElementById('motivoResponsable');

    function configurarSelect(campo, habilitado) {
        campo.required = habilitado;
        const selector = campo.tomselect;
        if (selector) {
            if (habilitado) selector.enable();
            else { selector.close(); selector.disable(); }
            // Tom Select conserva internamente el indicador de obligatoriedad.
            selector.isRequired = habilitado;
            selector.refreshValidity?.();
        }
        campo.disabled = !habilitado;
    }

    function actualizarFormulario() {
        const valor = accion.value;
        const reasignar = valor === 'REASIGNAR';
        const desasignar = valor === 'DESASIGNAR';
        const cambiaResponsable = reasignar || desasignar;

        planificacion.hidden = desasignar;
        configurarSelect(prioridad, !desasignar);

        const calendario = fecha._flatpickr;
        fecha.disabled = desasignar;
        // Flatpickr usa un campo oculto: la validación se hace al enviar.
        fecha.required = !calendario && !desasignar;
        if (calendario?.altInput) {
            calendario.altInput.disabled = desasignar;
            calendario.altInput.required = false;
            if (desasignar) calendario.close();
        }
        if (botonCalendario) botonCalendario.disabled = desasignar;
        if (desasignar && avisoFecha) avisoFecha.hidden = true;

        grupoResponsable.hidden = !reasignar;
        configurarSelect(nuevoResponsable, reasignar);

        grupoMotivo.hidden = !cambiaResponsable;
        motivo.disabled = !cambiaResponsable;
        motivo.required = cambiaResponsable;
    }

    accion.addEventListener('change', actualizarFormulario);
    actualizarFormulario();
});


// HU-06: confirmar una única vez antes del POST, incluso sin responsable.
document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('formEdicionTarea');
    const modal = document.getElementById('modalConfirmarEdicion');
    if (!form || !modal) return;

    const guardar = form.querySelector('button[type="submit"]');
    const confirmar = document.getElementById('confirmarModalEdicion');
    const volver = document.getElementById('volverModalEdicion');
    const cerrar = document.getElementById('cerrarModalEdicion');
    const accion = document.getElementById('accionResponsable');
    const nuevo = document.getElementById('idNuevoResponsable');
    const motivo = document.getElementById('motivoResponsable');
    const fecha = document.getElementById('fechaLimite');
    const avisoFecha = document.getElementById('fechaLimiteErrorCliente');
    let autorizado = false;
    let enviando = false;

    // Comparar contra la tarea persistida, no contra un formulario reenviado
    // con errores de validación. Los campos ocultos de asignación no cuentan.
    const valorCampo = id => document.getElementById(id)?.value ?? '';
    const hayResponsable = accion?.tagName === 'SELECT';
    const cambios = window.GeoFormCambios.crear({
        formulario: form,
        boton: guardar,
        estado: document.getElementById('estadoCambiosEdicion'),
        originales: [form.dataset.originalTitulo, form.dataset.originalDescripcion,
            'MANTENER', hayResponsable ? form.dataset.originalPrioridad : '',
            hayResponsable ? form.dataset.originalFecha : '', '', ''],
        leerActuales: () => {
            const operacion = hayResponsable ? accion.value : 'MANTENER';
            const planifica = hayResponsable && operacion !== 'DESASIGNAR';
            return [valorCampo('titulo'), valorCampo('descripcion'), operacion,
                planifica ? valorCampo('idPrioridad') : '',
                planifica ? valorCampo('fechaLimite') : '',
                operacion === 'REASIGNAR' ? valorCampo('idNuevoResponsable') : '',
                operacion === 'MANTENER' ? '' : valorCampo('motivoResponsable')];
        }
    });

    function validarFecha() {
        if (!fecha || fecha.disabled || fecha.value) return true;
        if (avisoFecha) avisoFecha.hidden = false;
        (fecha._flatpickr?.altInput || fecha).focus();
        return false;
    }

    function prepararModal() {
        const valor = accion?.tagName === 'SELECT' ? accion.value : 'MANTENER';
        const reasignar = valor === 'REASIGNAR';
        const desasignar = valor === 'DESASIGNAR';
        const cambia = reasignar || desasignar;
        modal.dataset.accion = valor;
        modal.querySelector('.geo-edicion-modal-guardar').hidden = desasignar;
        modal.querySelector('.geo-edicion-modal-alerta').hidden = !desasignar;
        document.getElementById('modalEdicionTitulo').textContent = reasignar
            ? 'Confirmar edición y reasignación' : desasignar
                ? 'Confirmar edición y desasignación' : 'Confirmar cambios';
        document.getElementById('modalEdicionSubtitulo').textContent = cambia
            ? 'Confirma los cambios de asignación de la tarea.' : 'Confirma la edición de la tarea.';
        document.getElementById('modalEdicionPregunta').textContent = reasignar
            ? '¿Deseas guardar los cambios y reasignar esta tarea?' : desasignar
                ? '¿Deseas guardar los cambios y dejar la tarea sin responsable?'
                : '¿Estás seguro de guardar los cambios realizados en esta tarea?';
        document.getElementById('modalEdicionResponsables').hidden = !cambia;
        document.getElementById('modalEdicionResponsableAnterior').textContent =
            document.getElementById('edicionResponsableActual')?.textContent.trim() || '';
        document.getElementById('modalEdicionResponsableNuevo').textContent = reasignar
            ? (nuevo?.selectedOptions[0]?.textContent.trim() || '') : desasignar ? 'Sin responsable asignado' : '';
        document.getElementById('modalEdicionMotivo').textContent = cambia ? (motivo?.value.trim() || '') : '';
        document.getElementById('modalEdicionAviso').textContent = reasignar
            ? 'La tarea volverá a Pendiente. Se conservarán la prioridad y fecha límite, salvo los cambios indicados en el formulario. La operación quedará registrada en el historial.'
            : desasignar ? 'La tarea volverá a Pendiente y quedará sin responsable, prioridad ni fecha límite. La operación quedará registrada en el historial.'
                : 'Las modificaciones realizadas quedarán registradas en el historial de actividad de la tarea.';
    }

    form.addEventListener('submit', (event) => {
        if (enviando || !cambios.actualizar()) { event.preventDefault(); return; }
        // Respetar la validación previa del calendario compartido.
        if (event.defaultPrevented) return;
        if (!validarFecha()) { event.preventDefault(); return; }
        if (autorizado) {
            enviando = true;
            confirmar.disabled = true;
            cambios.iniciarEnvio();
            modal.close();
            return; // Continúa el POST original con Thymeleaf y CSRF.
        }
        event.preventDefault();
        if (modal.open) return;
        prepararModal();
        modal.showModal();
    });

    volver.addEventListener('click', () => modal.close());
    cerrar.addEventListener('click', () => modal.close());
    confirmar.addEventListener('click', () => {
        if (enviando) return;
        // Cerrar antes de revalidar para poder enfocar un campo inválido.
        modal.close();
        autorizado = true;
        try { form.requestSubmit(guardar); }
        finally { autorizado = false; }
    });
    window.addEventListener('pageshow', event => {
        if (event.persisted) {
            enviando = false;
            autorizado = false;
            confirmar.disabled = false;
            cambios.actualizar();
        }
    });
    // Esc cierra el dialog nativo sin guardar; volver y X conservan lo escrito.
});

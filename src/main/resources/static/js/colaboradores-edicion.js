// HU-03: cambios reales y confirmación única de la edición de colaboradores.
document.addEventListener('DOMContentLoaded', () => {
    const porId = id => document.getElementById(id);
    const formulario = porId('collaboratorEditForm');
    const boton = porId('guardarEdicionColaborador');
    const estado = porId('estadoCambiosColaborador');
    const modal = porId('modalConfirmarColaborador');
    if (!formulario || !boton || !estado || !modal || !window.GeoFormCambios) return;

    const nombres = porId('nombres');
    const apellidos = porId('apellidos');
    const correo = porId('correo');
    const correoLocal = porId('correoLocal');
    const cargo = porId('cargo');
    const confirmar = porId('confirmarModalColaborador');
    const volver = porId('volverModalColaborador');
    const cerrar = porId('cerrarModalColaborador');
    const dominio = '@geosinergia.com.pe';
    const originales = [formulario.dataset.originalNombres,
        formulario.dataset.originalApellidos, formulario.dataset.originalCorreo,
        formulario.dataset.originalCargo, formulario.dataset.originalActivo];
    const activoOriginal = originales[4];
    if (!['true', 'false'].includes(activoOriginal)) return;
    let autorizado = false;
    let enviando = false;

    const activoActual = () => formulario.querySelector('input[name="activo"]:checked')?.value || '';
    function sincronizarCorreo() {
        const local = correoLocal.value.trim();
        correo.value = local ? local + dominio : '';
    }

    // Mantener las restricciones del DTO también en los campos del navegador.
    nombres.required = true;
    apellidos.required = true;
    formulario.querySelectorAll('input[name="activo"]').forEach(campo => campo.required = true);
    const patronNombre = /^[\p{L}]+(?:[ '-][\p{L}]+)*$/u;
    const patronCargo = /^$|^[\p{L}]+(?:[ -][\p{L}]+)*$/u;
    function validarCampos() {
        nombres.setCustomValidity(!nombres.value || patronNombre.test(nombres.value) ? '' : 'Los nombres solo pueden contener letras.');
        apellidos.setCustomValidity(!apellidos.value || patronNombre.test(apellidos.value) ? '' : 'Los apellidos solo pueden contener letras.');
        cargo.setCustomValidity(patronCargo.test(cargo.value) ? '' : 'El cargo solo puede contener letras.');
    }
    function leerActuales() {
        sincronizarCorreo();
        return [nombres.value, apellidos.value, correo.value, cargo.value, activoActual()];
    }
    formulario.addEventListener('input', validarCampos);
    formulario.addEventListener('change', validarCampos);
    validarCampos();
    const cambios = window.GeoFormCambios.crear({formulario, boton, estado, originales, leerActuales});

    function mostrarEstado(elemento, valor) {
        const activo = valor === 'true';
        elemento.classList.toggle('status-active', activo);
        elemento.classList.toggle('status-inactive', !activo);
        elemento.querySelector('[data-estado-texto]').textContent = activo ? 'Activo' : 'Inactivo';
    }
    function prepararModal() {
        const nuevoEstado = activoActual();
        const tipo = nuevoEstado === activoOriginal ? 'NORMAL' : nuevoEstado === 'true' ? 'ACTIVAR' : 'DESACTIVAR';
        modal.dataset.accion = tipo;
        modal.querySelectorAll('[data-modal-icono]').forEach(icono => icono.hidden = icono.dataset.modalIcono !== tipo);
        modal.querySelector('[data-aviso-info]').hidden = tipo === 'DESACTIVAR';
        modal.querySelector('[data-aviso-alerta]').hidden = tipo !== 'DESACTIVAR';
        porId('modalColaboradorTitulo').textContent = tipo === 'ACTIVAR' ? 'Confirmar edición y activación' : tipo === 'DESACTIVAR' ? 'Confirmar edición y desactivación' : 'Confirmar cambios';
        porId('modalColaboradorNombre').textContent = `${originales[0]} ${originales[1]}`.trim();
        const cargoOriginal = String(originales[3] || '').trim();
        porId('modalColaboradorCargo').textContent = cargoOriginal;
        porId('modalColaboradorCargo').hidden = !cargoOriginal;
        mostrarEstado(porId('modalColaboradorEstadoActual'), activoOriginal);
        mostrarEstado(porId('modalColaboradorEstadoNuevo'), nuevoEstado);
        porId('modalColaboradorEstadoNuevo').hidden = tipo === 'NORMAL';
        porId('modalColaboradorFlecha').hidden = tipo === 'NORMAL';
        porId('modalColaboradorPregunta').textContent = tipo === 'ACTIVAR'
            ? '¿Estás seguro de guardar los cambios y activar el acceso del colaborador?'
            : tipo === 'DESACTIVAR' ? '¿Estás seguro de guardar los cambios y desactivar el acceso del colaborador?'
                : '¿Estás seguro de guardar los cambios realizados en este colaborador?';
        porId('modalColaboradorAviso').textContent = tipo === 'ACTIVAR'
            ? 'El colaborador podrá volver a acceder al sistema utilizando sus credenciales.'
            : tipo === 'DESACTIVAR' ? 'El colaborador no podrá iniciar sesión en el sistema mientras permanezca inactivo. Su información registrada se conservará.'
                : 'Las modificaciones actualizarán la información registrada del colaborador.';
    }

    formulario.addEventListener('submit', evento => {
        if (evento.defaultPrevented) return;
        if (enviando || !cambios.actualizar()) { evento.preventDefault(); return; }
        validarCampos();
        if (!formulario.reportValidity()) { evento.preventDefault(); return; }
        if (autorizado) {
            enviando = true;
            confirmar.disabled = true;
            cambios.iniciarEnvio();
            return; // POST original, conservando token CSRF y validación del servidor.
        }
        evento.preventDefault();
        if (!modal.open) { prepararModal(); modal.showModal(); }
    });
    volver.addEventListener('click', () => modal.close());
    cerrar.addEventListener('click', () => modal.close());
    confirmar.addEventListener('click', () => {
        if (enviando || !modal.open) return;
        modal.close();
        autorizado = true;
        try { formulario.requestSubmit(boton); }
        finally { autorizado = false; }
    });
    window.addEventListener('pageshow', evento => {
        if (evento.persisted) {
            enviando = false;
            autorizado = false;
            confirmar.disabled = false;
            if (modal.open) modal.close();
            validarCampos();
            cambios.actualizar();
        }
    });
});

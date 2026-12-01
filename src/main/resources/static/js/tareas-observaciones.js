(() => {
    'use strict';
    const form = document.getElementById('formNuevaObservacion');
    if (!form) return;
    const contenido = document.getElementById('contenidoObservacion');
    const contador = document.getElementById('contadorObservacion');
    const guardar = document.getElementById('guardarObservacion');
    const modal = document.getElementById('modalConfirmarObservacion');
    const previa = document.getElementById('previaObservacion');
    const confirmar = document.getElementById('confirmarObservacion');
    let confirmado = false;
    const valido = () => contenido.value.trim().length > 0 && contenido.value.length <= 500;
    const actualizar = () => {
        contador.textContent = `${contenido.value.length} / 500 caracteres`;
        guardar.disabled = !valido();
    };
    contenido.addEventListener('input', actualizar);
    actualizar();
    form.addEventListener('submit', (event) => {
        if (!valido()) { event.preventDefault(); return; }
        if (confirmado) {
            guardar.disabled = true;
            confirmar.disabled = true;
            return;
        }
        event.preventDefault();
        previa.textContent = contenido.value.trim();
        if (!modal.open) modal.showModal();
    });
    modal.querySelectorAll('[data-cerrar-observacion]').forEach(boton => {
        boton.addEventListener('click', () => modal.close());
    });
    confirmar.addEventListener('click', () => {
        if (confirmado || !valido() || !form.checkValidity()) return;
        confirmado = true;
        modal.close();
        form.requestSubmit();
    });
    window.addEventListener('pageshow', () => {
        confirmado = false;
        confirmar.disabled = false;
        if (modal.open) modal.close();
        actualizar();
    });
})();

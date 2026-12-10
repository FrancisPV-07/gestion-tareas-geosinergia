document.addEventListener("DOMContentLoaded", () => {

    if (typeof TomSelect === "undefined") {
        return;
    }

    const campos = [
        "filtroResponsable",
        "filtroEstado",
        "filtroPrioridad",
        "filtroCumplimiento"
    ];

    campos.forEach((id) => {

        const select = document.getElementById(id);

        if (!select || select.tomselect) {
            return;
        }

        const opcionInicial =
            select.querySelector('option[value=""]');

        const textoInicial = opcionInicial
            ? opcionInicial.textContent.trim()
            : "Todos";

        function renderizarResponsable(data, escape) {

            const texto = data.text.trim();
            const sufijo = " (Inactivo)";

            if (String(data.value) === "0") {
                return '<span class="geo-responsable-sin-asignar">'
                    + escape(texto) + '</span>';
            }

            if (texto.endsWith(sufijo)) {
                return escape(texto.slice(0, -sufijo.length))
                    + ' <span class="geo-responsable-inactivo">'
                    + '(Inactivo)</span>';
            }

            return escape(texto);
        }

        const tomSelect = new TomSelect(select, {

            create: false,
            maxItems: 1,
            allowEmptyOption: true,

            placeholder: textoInicial,

            controlInput: null,
            searchField: [],

            closeAfterSelect: true,

            sortField: [
                { field: "$order" }
            ],

            // Personalizar solamente el selector de responsable

            ...(id === "filtroResponsable" ? {
                render: {
                    option: function (data, escape) {
                        return '<div>'
                            + renderizarResponsable(data, escape)
                            + '</div>';
                    },

                    item: function (data, escape) {
                        return '<div>'
                            + renderizarResponsable(data, escape)
                            + '</div>';
                    }
                }
            } : {}),

            onInitialize: function () {
                this.control.dataset.placeholder = textoInicial;
            }
        });

        // AF-08: Indicadores visuales de estado y prioridad

        if (id === "filtroEstado" || id === "filtroPrioridad") {

            function actualizarIndicador() {

                const valor = String(tomSelect.getValue());

                const opcion = Array.from(select.options)
                    .find(item => item.value === valor);

                const nombre = opcion
                    ? opcion.textContent.trim().toLowerCase()
                    : "";

                if (id === "filtroPrioridad") {
                    if (["alta", "media", "baja"].includes(nombre)) {

                        tomSelect.wrapper.dataset.prioridad = nombre;

                    } else if (nombre === "sin prioridad") {

                        tomSelect.wrapper.dataset.prioridad = "sin-definir";

                    } else {

                        delete tomSelect.wrapper.dataset.prioridad;
                    }
                } else {

                    const estados = {
                        "activas": "activas",
                        "pendiente": "pendiente",
                        "en proceso": "proceso",
                        "en revisión": "revision",
                        "completada": "completada",
                        "cancelada": "cancelada"
                    };

                    if (estados[nombre]) {

                        tomSelect.wrapper.dataset.estado = estados[nombre];

                    } else {

                        delete tomSelect.wrapper.dataset.estado;
                    }
                }
            }

            tomSelect.on("change", actualizarIndicador);

            actualizarIndicador();
        }

        // HU-12: Indicador visual de cumplimiento

        if (id === "filtroCumplimiento") {

            function actualizarIndicadorCumplimiento() {

                const valor = String(tomSelect.getValue());

                const criterios = {
                    "VENCIDA": "vencida",
                    "PROXIMA_A_VENCER": "proxima",
                    "A_TIEMPO": "a-tiempo",
                    "FUERA_DE_PLAZO": "fuera-de-plazo"
                };

                if (criterios[valor]) {

                    tomSelect.wrapper.dataset.cumplimiento =
                        criterios[valor];

                } else {

                    delete tomSelect.wrapper.dataset.cumplimiento;
                }
            }

            tomSelect.on(
                "change",
                actualizarIndicadorCumplimiento
            );

            actualizarIndicadorCumplimiento();
        }

    });

    /* AF-07: Limpiar filtros sin recargar */

    const botonLimpiar = document.getElementById("limpiarFiltros");

    botonLimpiar?.addEventListener("click", () => {

        const titulo = document.getElementById("filtroTitulo");

        if (titulo) {
            titulo.value = "";
        }

        // Restablecer los selectores

        campos.forEach((id) => {

            const campo = document.getElementById(id);

            if (!campo) return;

            if (campo.tomselect) {
                campo.tomselect.setValue("");
            } else {
                campo.value = "";
            }
        });

        // Limpiar los calendarios

        ["filtroFechaDesde", "filtroFechaHasta"].forEach((id) => {

            const campo = document.getElementById(id);

            if (!campo) return;

            if (campo._flatpickr) {
                campo._flatpickr.clear();
            } else {
                campo.value = "";
            }
        });

    });

    /* AF-07: Detectar cambios pendientes de aplicar */

    const indicadorPendientes =
        document.getElementById("cambiosPendientesFiltros");

    const camposFiltros = [
        "filtroTitulo",
        "filtroResponsable",
        "filtroEstado",
        "filtroPrioridad",
        "filtroFechaDesde",
        "filtroFechaHasta",
        "filtroCumplimiento"
    ];

    function obtenerValoresFiltros() {

        return JSON.stringify(

            camposFiltros.map((id) => {

                const campo = document.getElementById(id);

                return campo ? campo.value.trim() : "";

            })
        );
    }

    // Guardar los criterios aplicados al cargar la página

    let valoresIniciales = obtenerValoresFiltros();

    function verificarCambiosPendientes() {

        if (!indicadorPendientes) return;

        indicadorPendientes.hidden =
            obtenerValoresFiltros() === valoresIniciales;
    }

    // Detectar modificaciones de los campos

    camposFiltros.forEach((id) => {

        const campo = document.getElementById(id);

        campo?.addEventListener("input", verificarCambiosPendientes);

        campo?.addEventListener("change", verificarCambiosPendientes);

    });

    // AF-09.5: Limpieza inteligente de filtros

    botonLimpiar?.addEventListener("click", () => {

        // Verificar si existen filtros previamente aplicados

        const hayFiltrosAplicados = JSON.parse(valoresIniciales)
            .some(valor => valor !== "");

        verificarCambiosPendientes();

        // Actualizar la tabla solamente si había filtros aplicados

        if (hayFiltrosAplicados) {

            formularioFiltros?.requestSubmit();

        }

    });

    /* AF-09: Aplicar filtros sin recargar */

    const formularioFiltros =
        document.getElementById("formularioFiltros");

    const tarjetaTareas =
        document.getElementById("tarjetaAdministrarTareas");

    // Consulta reutilizable para aplicar, limpiar y paginar.

    async function consultarFiltros(url, valoresEnviados) {

        const filtros = tarjetaTareas?.querySelector(".geo-filtros");

        if (!filtros || filtros.parentElement !== tarjetaTareas) {
            window.location.assign(url.href);
            return;
        }

        const botonAplicar =
            formularioFiltros.querySelector('button[type="submit"]');

        // Evitar consultas simultáneas.
        if (botonAplicar.disabled) return;

        botonAplicar.disabled = true;

        botonLimpiar.disabled = true;

        try {

            const respuesta = await fetch(url);

            if (!respuesta.ok || respuesta.redirected) {
                throw new Error("No se pudo completar la consulta");
            }

            const html = await respuesta.text();

            const documento = new DOMParser()
                .parseFromString(html, "text/html");

            const nuevaTarjeta =
                documento.getElementById("tarjetaAdministrarTareas");

            const nuevosFiltros =
                nuevaTarjeta?.querySelector(".geo-filtros");

            const nuevoResumen =
                nuevosFiltros?.querySelector("summary");

            const resumenActual =
                filtros.querySelector("summary");

            if (!nuevosFiltros || !nuevoResumen || !resumenActual) {
                throw new Error("No se encontraron los resultados");
            }

            // Mantener temporalmente la validación tradicional.

            if (documento.getElementById("mensajeErrorFiltros")) {
                window.location.assign(url.href);
                return;
            }

            // Preparar los nuevos resultados.

            const resultados = document.createDocumentFragment();

            let nuevoElemento = nuevosFiltros.nextElementSibling;

            while (nuevoElemento) {

                resultados.appendChild(
                    nuevoElemento.cloneNode(true)
                );

                nuevoElemento = nuevoElemento.nextElementSibling;
            }

            // Retirar los resultados anteriores.

            while (filtros.nextElementSibling) {
                filtros.nextElementSibling.remove();
            }

            // Incorporar los resultados actualizados.

            tarjetaTareas.appendChild(resultados);

            // Actualizar la cabecera y su contador.

            resumenActual.replaceWith(nuevoResumen.cloneNode(true));

            // Mantener abierto el bloque de filtros.

            filtros.open = true;

            // Retirar un posible mensaje de error anterior.

            document.getElementById("mensajeErrorFiltros")?.remove();

            // Actualizar los criterios aplicados.

            valoresIniciales = valoresEnviados;

            verificarCambiosPendientes();

            // Actualizar la URL sin recargar.

            window.history.replaceState(null, "", url.href);

        } catch (error) {

            // Utilizar la navegación tradicional como respaldo.

            console.error(error);

            window.location.assign(url.href);

        } finally {

            botonAplicar.disabled = false;

            botonLimpiar.disabled = false;
        }

    }

    // Aplicar filtros sin recargar la página.

    formularioFiltros?.addEventListener("submit", (evento) => {

        if (!tarjetaTareas || typeof fetch !== "function") {
            return;
        }

        evento.preventDefault();

        const url = new URL(formularioFiltros.action);

        url.search = new URLSearchParams(
            new FormData(formularioFiltros)
        ).toString();

        consultarFiltros(url, obtenerValoresFiltros());

    });

    // AF-09.4.1: Paginación sin recargar.

    tarjetaTareas?.addEventListener("click", (evento) => {

        const enlace = evento.target.closest(
            ".geo-paginacion a[href]"
        );

        if (!enlace || typeof fetch !== "function") {
            return;
        }

        // Conservar la apertura en otra pestaña.
        if (evento.ctrlKey || evento.metaKey ||
            evento.shiftKey || evento.altKey ||
            evento.button !== 0) {
            return;
        }

        evento.preventDefault();

        const url = new URL(enlace.href);

        // Paginar usando los filtros aplicados, no los cambios pendientes.
        consultarFiltros(url, valoresIniciales);

    });
});

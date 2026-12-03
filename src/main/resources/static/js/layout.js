
const sidebarToggle = document.getElementById("sidebarToggle");
const appLayout = document.querySelector(".app-layout");
const sidebar = document.getElementById("appSidebar");
const sidebarMobileClose = document.getElementById("sidebarMobileClose");
const mainArea = document.querySelector(".main-area");

if (sidebarToggle && appLayout && sidebar && mainArea) {

    const mobileMedia = window.matchMedia("(max-width: 600px)");
    const tabletMedia = window.matchMedia("(max-width: 850px)");

    let modoActual = null;

    // Fondo superpuesto del menú móvil
    const backdrop = document.createElement("div");
    backdrop.className = "sidebar-backdrop";
    backdrop.setAttribute("aria-hidden", "true");

    appLayout.appendChild(backdrop);

    sidebarToggle.setAttribute("aria-controls", "appSidebar");

    // Determinar el modo según el ancho disponible
    function obtenerModo() {
        if (mobileMedia.matches) {
            return "mobile";
        }

        if (tabletMedia.matches) {
            return "tablet";
        }

        return "desktop";
    }

    // Actualizar los atributos de accesibilidad
    function actualizarBoton() {
        const esMovil = modoActual === "mobile";

        const expandido = esMovil
            ? appLayout.classList.contains("mobile-sidebar-open")
            : !appLayout.classList.contains("sidebar-collapsed");

        sidebarToggle.setAttribute("aria-expanded", expandido);

        sidebarToggle.setAttribute(
            "aria-label",
            esMovil
                ? (expandido
                    ? "Cerrar menú lateral"
                    : "Abrir menú lateral")
                : (expandido
                    ? "Contraer menú lateral"
                    : "Expandir menú lateral")
        );
    }

    // Abrir o cerrar el menú móvil
    function establecerMenuMovil(abierto, devolverFoco = false) {

        appLayout.classList.toggle("mobile-sidebar-open", abierto);
        document.body.classList.toggle("mobile-sidebar-open", abierto);

        mainArea.inert = abierto;

        actualizarBoton();

        if (abierto && sidebarMobileClose) {
            sidebarMobileClose.focus();
        } else if (devolverFoco) {
            sidebarToggle.focus();
        }
    }

    // Configurar el estado inicial y los cambios de resolución
    function actualizarModo() {

        const nuevoModo = obtenerModo();

        if (nuevoModo === modoActual) {
            return;
        }

        const menuEstabaAbierto =
            appLayout.classList.contains("mobile-sidebar-open");

        modoActual = nuevoModo;

        establecerMenuMovil(false);

        appLayout.classList.toggle(
            "sidebar-collapsed",
            modoActual === "tablet"
        );

        actualizarBoton();

        if (menuEstabaAbierto) {
            sidebarToggle.focus();
        }
    }

    // Botón principal del menú
    sidebarToggle.addEventListener("click", () => {

        if (modoActual === "mobile") {

            const abierto =
                appLayout.classList.contains("mobile-sidebar-open");

            establecerMenuMovil(!abierto, abierto);

        } else {

            appLayout.classList.toggle("sidebar-collapsed");
            actualizarBoton();
        }
    });

    // Cerrar mediante el botón del sidebar
    if (sidebarMobileClose) {
        sidebarMobileClose.addEventListener("click", () => {
            establecerMenuMovil(false, true);
        });
    }

    // Cerrar al presionar fuera del sidebar
    backdrop.addEventListener("click", () => {
        establecerMenuMovil(false, true);
    });

    // Cerrar mediante la tecla Escape
    document.addEventListener("keydown", (event) => {

        if (event.key === "Escape" &&
            appLayout.classList.contains("mobile-sidebar-open")) {

            establecerMenuMovil(false, true);
        }
    });

    // Detectar cambios de tamaño y orientación
    mobileMedia.addEventListener("change", actualizarModo);
    tabletMedia.addEventListener("change", actualizarModo);

    // Configuración inicial
    actualizarModo();
}

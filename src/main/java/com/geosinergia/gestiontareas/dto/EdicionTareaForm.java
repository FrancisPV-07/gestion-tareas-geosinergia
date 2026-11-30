package com.geosinergia.gestiontareas.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class EdicionTareaForm {

    // ==========================================
    // HU-06: DATOS GENERALES
    // ==========================================

    @NotBlank(message = "El titulo de la tarea es obligatorio.")
    @Size(max = 150,
          message = "El titulo no puede superar los 150 caracteres.")
    private String titulo;

    @NotBlank(message = "La descripcion de la tarea es obligatoria.")
    private String descripcion;

    // ==========================================
    // HU-06: DATOS DE ASIGNACION
    // ==========================================

    private Long idPrioridad;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaLimite;

    // MANTENER, REASIGNAR o DESASIGNAR
    private String accionResponsable = "MANTENER";

    private Long idNuevoResponsable;

    @Size(max = 500,
          message = "El motivo no puede superar los 500 caracteres.")
    private String motivoResponsable;

    // ==========================================
    // GETTERS Y SETTERS
    // ==========================================

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Long getIdPrioridad() {
        return idPrioridad;
    }

    public void setIdPrioridad(Long idPrioridad) {
        this.idPrioridad = idPrioridad;
    }

    public LocalDate getFechaLimite() {
        return fechaLimite;
    }

    public void setFechaLimite(LocalDate fechaLimite) {
        this.fechaLimite = fechaLimite;
    }

    public String getAccionResponsable() {
        return accionResponsable;
    }

    public void setAccionResponsable(String accionResponsable) {
        this.accionResponsable = accionResponsable;
    }

    public Long getIdNuevoResponsable() {
        return idNuevoResponsable;
    }

    public void setIdNuevoResponsable(Long idNuevoResponsable) {
        this.idNuevoResponsable = idNuevoResponsable;
    }

    public String getMotivoResponsable() {
        return motivoResponsable;
    }

    public void setMotivoResponsable(String motivoResponsable) {
        this.motivoResponsable = motivoResponsable;
    }
}

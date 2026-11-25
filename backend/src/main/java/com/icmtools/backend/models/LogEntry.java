package com.icmtools.backend.models;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Registro de log persistido en la tabla de base de datos (clase Log del legado).
 */
@Entity
@Table(name = "logs")
public class LogEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String pantalla;

    @Column(nullable = false, length = 100)
    private String metodo;

    @Column(nullable = false, length = 4000)
    private String mensaje;

    @Column(length = 320)
    private String usuario;

    @Column(nullable = false)
    private LocalDateTime fecha;

    public LogEntry() {
    }

    public LogEntry(String pantalla, String metodo, String mensaje, String usuario) {
        this.pantalla = pantalla;
        this.metodo = metodo;
        this.mensaje = mensaje;
        this.usuario = usuario;
        this.fecha = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getPantalla() { return pantalla; }
    public void setPantalla(String pantalla) { this.pantalla = pantalla; }
    public String getMetodo() { return metodo; }
    public void setMetodo(String metodo) { this.metodo = metodo; }
    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
}

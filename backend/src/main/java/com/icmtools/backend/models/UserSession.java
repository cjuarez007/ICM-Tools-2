package com.icmtools.backend.models;

import java.io.Serializable;

/**
 * Usuario autenticado guardado en la sesion HTTP bajo la clave "User",
 * equivalente a Session("User") del sistema legado.
 */
public class UserSession implements Serializable {

    private String email;
    private String model;

    public UserSession() {
    }

    public UserSession(String email, String model) {
        this.email = email;
        this.model = model;
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
}

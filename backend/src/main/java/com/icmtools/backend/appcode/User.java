package com.icmtools.backend.appcode;

import java.io.Serializable;

/**
 * Datos del usuario almacenados en la sesion.
 */
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    private String model;
    private String name;
    private String email;
    private boolean authenticated;
    private String dataBase;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    public String getDataBase() {
        return dataBase;
    }

    public void setDataBase(String dataBase) {
        this.dataBase = dataBase;
    }

    /**
     * Conserva el metodo original, pendiente de integracion con Varicent ICM.
     * Actualmente no autentica ni modifica el estado del usuario.
     */
    public void authenticate() {
    }
}

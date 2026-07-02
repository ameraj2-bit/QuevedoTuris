package com.example.quevedoturis;

public class ComboItem {
    public String id;
    public String descripcion;

    public ComboItem(String id, String descripcion) {
        this.id = id;
        this.descripcion = descripcion;
    }

    @Override
    public String toString() {
        return descripcion;
    }
}

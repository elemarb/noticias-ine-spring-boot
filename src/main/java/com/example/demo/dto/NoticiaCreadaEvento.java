package com.example.demo.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Evento "noticia.creada" que viaja por la cola (Clase 13).
 * Es un POJO serializado a JSON: lleva SOLO lo que el consumidor necesita
 * saber (id y titulo); el resto se vuelve a leer de la BD si hace falta.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NoticiaCreadaEvento {

    private Integer id;
    private String titulo;
    private String fecha;
}

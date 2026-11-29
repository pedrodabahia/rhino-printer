package br.com.pizzariarhino.printer.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** {@code {"id":1,"name":"Cozinha"}} */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NamedRef(long id, String name) {
}

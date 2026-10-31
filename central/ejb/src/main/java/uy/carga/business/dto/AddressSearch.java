package uy.carga.business.dto;

import java.util.List;

/** {@code available} en false cuando Nominatim no respondió. La lista vacía es una búsqueda sin resultados. */
public record AddressSearch(boolean available, List<AddressMatch> matches) {}

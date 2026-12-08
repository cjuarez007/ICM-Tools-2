package com.icmtools.excepciones.dto;

import java.math.BigDecimal;

public record ConfiguracionExcepcion(String plaza, String district, String idWageType, String idJobKey,
                                     BigDecimal maximumValue, boolean allowsNegative, boolean isActive) {}

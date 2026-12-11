
package com.icmtools.integrations.icm.application.mappers;

import com.icmtools.integrations.icm.application.dto.IcmQueryResponseDto;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.*;

public final class IcmQueryMapper {

    private IcmQueryMapper() {
    }

    public static <T> List<T> mapResponse(
            IcmQueryResponseDto response,
            Class<T> targetClass) {

        List<T> result = new ArrayList<>();

        if (response == null ||
                response.data() == null ||
                response.columnDefinitions() == null) {
            return result;
        }

        Map<String, Integer> columnIndexes = new HashMap<>();

        for (int i = 0; i < response.columnDefinitions().size(); i++) {
            String columnName = response.columnDefinitions()
                    .get(i).name();

            columnIndexes.put(
                    columnName.toLowerCase(Locale.ROOT),
                    i
            );
        }

        if (!targetClass.isRecord()) {
            throw new IllegalArgumentException(
                    "El DTO debe ser un record: " +
                            targetClass.getSimpleName()
            );
        }

        RecordComponent[] components =
                targetClass.getRecordComponents();

        Class<?>[] parameterTypes = Arrays.stream(components)
                .map(RecordComponent::getType)
                .toArray(Class<?>[]::new);

        try {
            Constructor<T> constructor =
                    targetClass.getDeclaredConstructor(parameterTypes);

            for (List<Object> row : response.data()) {

                Object[] arguments = new Object[components.length];

                for (int i = 0; i < components.length; i++) {

                    RecordComponent component = components[i];

                    Integer columnIndex = columnIndexes.get(
                            component.getName().toLowerCase(Locale.ROOT)
                    );

                    if (columnIndex == null || columnIndex >= row.size()) {
                        arguments[i] = null;
                        continue;
                    }

                    Object value = row.get(columnIndex);

                    arguments[i] = convertValue(
                            value,
                            component.getType()
                    );
                }

                result.add(constructor.newInstance(arguments));
            }

        } catch (ReflectiveOperationException ex) {

            throw new RuntimeException(
                    "No se pudo mapear la respuesta de ICM a " +
                            targetClass.getSimpleName(),
                    ex
            );
        }

        return result;
    }

    private static Object convertValue(
            Object value,
            Class<?> targetType) {

        if (value == null) {
            return null;
        }

        if (targetType.isAssignableFrom(value.getClass())) {
            return value;
        }

        if (targetType == String.class) {
            return String.valueOf(value);
        }

        if (targetType == Integer.class || targetType == int.class) {
            return Integer.valueOf(value.toString());
        }

        if (targetType == Long.class || targetType == long.class) {
            return Long.valueOf(value.toString());
        }

        if (targetType == Double.class || targetType == double.class) {
            return Double.valueOf(value.toString());
        }

        if (targetType == Boolean.class || targetType == boolean.class) {
            return Boolean.valueOf(value.toString());
        }

        if (targetType == LocalDate.class) {
            return LocalDate.parse(value.toString());
        }

        if (targetType == LocalDateTime.class) {
            return LocalDateTime.parse(value.toString());
        }

        if (targetType == OffsetDateTime.class) {
            return OffsetDateTime.parse(value.toString());
        }

        throw new IllegalArgumentException(
                "Tipo de conversión no soportado: " +
                        targetType.getSimpleName()
        );
    }
}

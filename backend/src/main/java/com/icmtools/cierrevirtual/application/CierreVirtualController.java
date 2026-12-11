package com.icmtools.cierrevirtual.application;

import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.icmtools.backend.appcode.User;
import com.icmtools.shared.periods.application.dto.PeriodDto;
import com.icmtools.shared.periods.application.services.PeriodService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/cierrevirtual")
public class CierreVirtualController {

    private final PeriodService periodService;

    public CierreVirtualController(PeriodService periodService) {
        this.periodService = periodService;
    }

    /** Periodos del modelo del usuario de sesion (CargarPeriodos del legado). */
    @GetMapping("/periods")
    public ResponseEntity<List<PeriodDto>> getPeriods(HttpServletRequest request) {
        List<PeriodDto> periodos = periodService.getPeriods(2, getModel(usuarioSesion(request)).toLowerCase(Locale.ROOT));
        return periodos.isEmpty() ? ResponseEntity.noContent().build() : ResponseEntity.ok(periodos);
    }

    private static User usuarioSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute("User");
        if (!(sessionUser instanceof User user) || user.getModel() == null || user.getModel().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere un usuario de sesion con modelo");
        }
        return user;
    }

    /** Mismo criterio que Excepciones: si el modelo es DEBUG se usa femcoepqa. */
    private static String getModel(User user) {
        return "DEBUG".equalsIgnoreCase(user.getModel()) ? "femcoepqa" : user.getModel();
    }
}

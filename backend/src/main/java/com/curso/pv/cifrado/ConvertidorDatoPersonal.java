package com.curso.pv.cifrado;

import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

@Converter
@Component
public class ConvertidorDatoPersonal extends ConvertidorCifrado {

    public ConvertidorDatoPersonal(ServicioCifrado cifrado) {
        super(cifrado, ContextosCifrado.DATO_PERSONAL);
    }
}

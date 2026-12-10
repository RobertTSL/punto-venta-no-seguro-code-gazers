package com.curso.pv.cifrado;

import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

@Converter
@Component
public class ConvertidorPan extends ConvertidorCifrado {

    public ConvertidorPan(ServicioCifrado cifrado) {
        super(cifrado, ContextosCifrado.PAN);
    }
}

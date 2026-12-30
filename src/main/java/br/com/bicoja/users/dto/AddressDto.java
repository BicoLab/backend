package br.com.bicoja.users.dto;

import br.com.bicoja.users.Address;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressDto(
        @NotBlank(message = "Informe o CEP")
        @Pattern(regexp = "\\d{5}-?\\d{3}", message = "CEP inválido")
        String cep,

        @NotBlank(message = "Informe a rua")
        @Size(max = 160)
        String street,

        @NotBlank(message = "Informe o número")
        @Size(max = 20)
        String number,

        @Size(max = 80)
        String complement,

        @NotBlank(message = "Informe o bairro")
        @Size(max = 80)
        String neighborhood,
        @NotBlank(message = "Informe a cidade")
        @Size(max = 80)
        String city,

        @NotBlank(message = "Informe o estado")
        @Pattern(regexp = "[A-Za-z]{2}", message = "Use a sigla do estado, como MT")
        String state
)
{

    public Address toAddress() {
        return new Address(cep.replace("-", ""), street, number, complement, neighborhood, city, state.toUpperCase());
    }

    public static AddressDto from(Address a) {
        return new AddressDto(formatCep(a.getCep()), a.getStreet(), a.getNumber(), a.getComplement(),
                a.getNeighborhood(), a.getCity(), a.getState());
    }

    private static String formatCep(String digits) {
        return digits.substring(0, 5) + "-" + digits.substring(5);
    }
}

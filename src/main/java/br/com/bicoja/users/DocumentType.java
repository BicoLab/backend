package br.com.bicoja.users;

public enum DocumentType {
    RG,
    CNH,
    SELFIE;

    public boolean isIdentity() {
        return this == RG || this == CNH;
    }
}

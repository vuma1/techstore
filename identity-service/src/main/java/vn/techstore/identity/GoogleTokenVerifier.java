package vn.techstore.identity;

public interface GoogleTokenVerifier {
    GoogleUser verify(String idToken, String expectedClientId);

    record GoogleUser(String email, String fullName, String picture) {
    }
}

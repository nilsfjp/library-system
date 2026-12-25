package member;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MemberMapperTest {

    private final MemberMapper mapper = new MemberMapper();

    @Test
    void toProfileDtoAndToAdminDtoMapExpectedFields() {
        LocalDate joined = LocalDate.of(2022, 10, 14);
        Member member = new Member(
                1, "Emma", "Hill", "emma.hill88@email.com",
                joined, "premium", "active", "hashed-secret", "LIBRARIAN"
        );

        MemberProfileDto profile = mapper.toProfileDto(member);
        assertEquals("Emma", profile.getFirstName());
        assertEquals("Hill", profile.getLastName());
        assertEquals("emma.hill88@email.com", profile.getEmail());
        assertEquals(joined, profile.getMembershipDate());
        assertEquals("premium", profile.getMembershipType());
        assertEquals("active", profile.getStatus());

        MemberAdminDto admin = mapper.toAdminDto(member);
        assertEquals(1, admin.getId());
        assertEquals("Emma", admin.getFirstName());
        assertEquals("Hill", admin.getLastName());
        assertEquals("emma.hill88@email.com", admin.getEmail());
        assertEquals(joined, admin.getMembershipDate());
        assertEquals("premium", admin.getMembershipType());
        assertEquals("active", admin.getStatus());
        assertEquals("LIBRARIAN", admin.getRole());
    }

    @Test
    void updateMemberFromDtoUpdatesEditableFieldsWhilePreservingIdentityAndCredentials() {
        Member member = new Member(
                8, "Abigail", "Thomas", "abigail.thomas4@email.com",
                LocalDate.of(2021, 7, 30), "standard", "active", "stored-hash", "READER"
        );

        UpdateMemberDto dto = new UpdateMemberDto();
        dto.setId(8);
        dto.setFirstName("Abby");
        dto.setLastName("Lind");
        dto.setEmail("abby.lind@email.com");
        dto.setMembershipDate(LocalDate.of(2023, 1, 1));
        dto.setMembershipType("premium");
        dto.setStatus("suspended");

        mapper.updateMemberFromDto(dto, member);

        assertEquals(8, member.getId());
        assertEquals("Abby", member.getFirstName());
        assertEquals("Lind", member.getLastName());
        assertEquals("abby.lind@email.com", member.getEmail());
        assertEquals(LocalDate.of(2023, 1, 1), member.getMembershipDate());
        assertEquals("premium", member.getMembershipType());
        assertEquals("suspended", member.getStatus());
        assertEquals("stored-hash", member.getPassword());
        assertEquals("READER", member.getRole());
    }

    @Test
    void updateMemberProfileFromDtoOnlyChangesNameAndEmail() {
        LocalDate originalDate = LocalDate.of(2021, 7, 30);
        Member member = new Member(
                8, "Abigail", "Thomas", "abigail.thomas4@email.com",
                originalDate, "standard", "active", "stored-hash", "READER"
        );

        UpdateMyProfileDto dto = new UpdateMyProfileDto();
        dto.setFirstName("Gail");
        dto.setLastName("Nilsson");
        dto.setEmail("gail.nilsson@email.com");

        mapper.updateMemberProfileFromDto(dto, member);

        assertEquals("Gail", member.getFirstName());
        assertEquals("Nilsson", member.getLastName());
        assertEquals("gail.nilsson@email.com", member.getEmail());
        assertEquals(originalDate, member.getMembershipDate());
        assertEquals("standard", member.getMembershipType());
        assertEquals("active", member.getStatus());
        assertEquals("stored-hash", member.getPassword());
        assertEquals("READER", member.getRole());
    }

    @Test
    void fromCreateDtoMapsRegistrationFields() {
        CreateMemberDto dto = new CreateMemberDto();
        dto.setFirstName("Nils");
        dto.setLastName("Paulsson");
        dto.setEmail("nils@example.com");
        dto.setPassword("PlainPass123");

        Member member = mapper.fromCreateDto(dto);

        assertEquals("Nils", member.getFirstName());
        assertEquals("Paulsson", member.getLastName());
        assertEquals("nils@example.com", member.getEmail());
        assertEquals("PlainPass123", member.getPassword());
    }
}

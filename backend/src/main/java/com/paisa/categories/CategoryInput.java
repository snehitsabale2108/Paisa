package com.paisa.categories;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryInput(
        @NotBlank(message = "Give the category a name.") @Size(max = 40, message = "Use a shorter name.") String name,
        @NotNull(message = "Choose income or spending.")
        @Pattern(regexp = "INCOME|EXPENSE", message = "Choose income or spending.") String type,
        @NotBlank(message = "Choose an icon.") @Size(max = 30, message = "Choose an icon.") String icon,
        @NotBlank(message = "Choose a colour.") @Size(max = 12, message = "Choose a colour.") String color) {

    public void copyTo(Category c) {
        c.setName(name.trim());
        c.setType(type);
        c.setIcon(icon);
        c.setColor(color);
    }
}

package com.pt.PerformanceTracker.security.keycloak.util;


import lombok.experimental.UtilityClass;
@UtilityClass
public class NameParser
{

    public String getFirstName(String name)
    {

        if (name == null || name.isBlank())
        {
            return null;
        }

        String cleanedName = name.trim();

        int spaceIndex = cleanedName.indexOf(" ");

        if (spaceIndex == -1)
        {
            return cleanedName;
        }

        return cleanedName.substring(0, spaceIndex).trim();
    }

    public String getLastName(String name) {

        if (name == null || name.isBlank())
        {
            return null;
        }

        String cleanedName = name.trim();

        int spaceIndex = cleanedName.indexOf(" ");

        if (spaceIndex == -1)
        {
            return null;
        }

        String lastName = cleanedName.substring(spaceIndex + 1).trim();

        return lastName.isBlank() ? null : lastName;
    }
}
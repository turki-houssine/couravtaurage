package com.firstapp.courvoiturage.book.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir:uploads/photos-profil}")
    private String uploadDir;

    @Value("${app.upload.vehicules.dir:uploads/photos-vehicules}")
    private String uploadVehiculesDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String cheminAbsoluProfil = new File(uploadDir).getAbsolutePath();
        String cheminAbsoluVehicules = new File(uploadVehiculesDir).getAbsolutePath();

        registry.addResourceHandler("/uploads/photos-profil/**")
                .addResourceLocations("file:" + cheminAbsoluProfil + File.separator);

        registry.addResourceHandler("/uploads/photos-vehicules/**")
                .addResourceLocations("file:" + cheminAbsoluVehicules + File.separator);
    }

}
package it.niedermann.nextcloud.tables.features.application;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import it.niedermann.nextcloud.tables.R;

/// The server supports more icons than this app brings along. Unknown ones are kept and displayed as [#DEFAULT].
public class ApplicationIcon {

    public static final String DEFAULT = "apps";

    private static final Map<String, Integer> ICONS;

    static {
        final var icons = new LinkedHashMap<String, Integer>();
        icons.put(DEFAULT, R.drawable.application_icon_apps);
        icons.put("account", R.drawable.application_icon_account);
        icons.put("alarm", R.drawable.application_icon_alarm);
        icons.put("anchor", R.drawable.application_icon_anchor);
        icons.put("assistant", R.drawable.application_icon_assistant);
        icons.put("bank", R.drawable.application_icon_bank);
        icons.put("basket", R.drawable.application_icon_basket);
        icons.put("bed", R.drawable.application_icon_bed);
        icons.put("bell", R.drawable.application_icon_bell);
        icons.put("bike", R.drawable.application_icon_bike);
        icons.put("book", R.drawable.application_icon_book);
        icons.put("bookmark", R.drawable.application_icon_bookmark);
        icons.put("briefcase", R.drawable.application_icon_briefcase);
        icons.put("brush", R.drawable.application_icon_brush);
        icons.put("bug", R.drawable.application_icon_bug);
        icons.put("bullhorn", R.drawable.application_icon_bullhorn);
        icons.put("bus", R.drawable.application_icon_bus);
        icons.put("cake", R.drawable.application_icon_cake);
        icons.put("calendar", R.drawable.application_icon_calendar);
        icons.put("camera", R.drawable.application_icon_camera);
        icons.put("car", R.drawable.application_icon_car);
        icons.put("cart", R.drawable.application_icon_cart);
        icons.put("cellphone", R.drawable.application_icon_cellphone);
        icons.put("charity", R.drawable.application_icon_charity);
        icons.put("city", R.drawable.application_icon_city);
        icons.put("clock", R.drawable.application_icon_clock);
        icons.put("cloud", R.drawable.application_icon_cloud);
        icons.put("coffee", R.drawable.application_icon_coffee);
        icons.put("cog", R.drawable.application_icon_cog);
        icons.put("compass", R.drawable.application_icon_compass);
        icons.put("contacts", R.drawable.application_icon_contacts);
        icons.put("controller", R.drawable.application_icon_controller);
        icons.put("crowd", R.drawable.application_icon_crowd);
        icons.put("earth", R.drawable.application_icon_earth);
        icons.put("email", R.drawable.application_icon_email);
        icons.put("file", R.drawable.application_icon_file);
        icons.put("film", R.drawable.application_icon_film);
        icons.put("finance", R.drawable.application_icon_finance);
        icons.put("fire", R.drawable.application_icon_fire);
        icons.put("flag", R.drawable.application_icon_flag);
        icons.put("flower", R.drawable.application_icon_flower);
        icons.put("folder", R.drawable.application_icon_folder);
        icons.put("food", R.drawable.application_icon_food);
        icons.put("football", R.drawable.application_icon_football);
        icons.put("forum", R.drawable.application_icon_forum);
        icons.put("headphones", R.drawable.application_icon_headphones);
        icons.put("heart", R.drawable.application_icon_heart);
        icons.put("home", R.drawable.application_icon_home);
        icons.put("human", R.drawable.application_icon_human);
        icons.put("image", R.drawable.application_icon_image);
        icons.put("information", R.drawable.application_icon_information);
        icons.put("key", R.drawable.application_icon_key);
        icons.put("label", R.drawable.application_icon_label);
        icons.put("laptop", R.drawable.application_icon_laptop);
        icons.put("library", R.drawable.application_icon_library);
        icons.put("lightbulb", R.drawable.application_icon_lightbulb);
        icons.put("link", R.drawable.application_icon_link);
        icons.put("lock", R.drawable.application_icon_lock);
        icons.put("map", R.drawable.application_icon_map);
        icons.put("message", R.drawable.application_icon_message);
        icons.put("palette", R.drawable.application_icon_palette);
        icons.put("pencil", R.drawable.application_icon_pencil);
        icons.put("phone", R.drawable.application_icon_phone);
        icons.put("pizza", R.drawable.application_icon_pizza);
        icons.put("printer", R.drawable.application_icon_printer);
        icons.put("puzzle", R.drawable.application_icon_puzzle);
        icons.put("rocket", R.drawable.application_icon_rocket);
        icons.put("school", R.drawable.application_icon_school);
        icons.put("security", R.drawable.application_icon_security);
        icons.put("shopping", R.drawable.application_icon_shopping);
        icons.put("star", R.drawable.application_icon_star);
        icons.put("store", R.drawable.application_icon_store);
        icons.put("tag", R.drawable.application_icon_tag);
        icons.put("toolbox", R.drawable.application_icon_toolbox);
        icons.put("train", R.drawable.application_icon_train);
        icons.put("truck", R.drawable.application_icon_truck);
        icons.put("video", R.drawable.application_icon_video);
        icons.put("wallet", R.drawable.application_icon_wallet);
        icons.put("water", R.drawable.application_icon_water);
        icons.put("web", R.drawable.application_icon_web);
        icons.put("wrench", R.drawable.application_icon_wrench);
        ICONS = Collections.unmodifiableMap(icons);
    }

    private ApplicationIcon() {
        throw new UnsupportedOperationException("This class must not get instantiated");
    }

    @NonNull
    public static List<String> getNames() {
        return List.copyOf(ICONS.keySet());
    }

    @DrawableRes
    public static int getDrawable(@NonNull String name) {
        return ICONS.getOrDefault(name, R.drawable.application_icon_apps);
    }
}

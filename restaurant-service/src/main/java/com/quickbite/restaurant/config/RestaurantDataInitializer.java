package com.quickbite.restaurant.config;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.quickbite.restaurant.entity.MenuCategory;
import com.quickbite.restaurant.entity.MenuItem;
import com.quickbite.restaurant.entity.Restaurant;
import com.quickbite.restaurant.repository.MenuItemRepository;
import com.quickbite.restaurant.repository.RestaurantRepository;

/**
 * Loads realistic sample restaurants and menus on first start so the React frontend has
 * something to display during Review 1. The initialiser is idempotent - a restaurant is only
 * created when one with the same name does not exist yet.
 *
 * <p>Disable with {@code quickbite.demo-data.enabled=false}. To start from an empty database
 * simply delete the folder {@code restaurant-service/data}.</p>
 */
@Component
public class RestaurantDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RestaurantDataInitializer.class);

    private final RestaurantRepository restaurantRepository;
    private final MenuItemRepository menuItemRepository;
    private final boolean enabled;

    public RestaurantDataInitializer(RestaurantRepository restaurantRepository,
                                     MenuItemRepository menuItemRepository,
                                     @Value("${quickbite.demo-data.enabled:true}") boolean enabled) {
        this.restaurantRepository = restaurantRepository;
        this.menuItemRepository = menuItemRepository;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        seedDemandBiteBiryaniHouse();
        seedPizzaCorner();
        seedSouthIndianKitchen();
        seedBurgerJunction();
        log.info("Restaurant sample data ready: {} restaurants, {} menu items",
                restaurantRepository.count(), menuItemRepository.count());
    }

    // ---------------------------------------------------------------- helpers

    private Restaurant createRestaurant(String name, String tagline, String description, String cuisine,
                                        String city, String addressLine, String phone, String rating,
                                        int deliveryTimeMinutes, String priceForTwo, String imageKeyword) {
        Restaurant restaurant = new Restaurant(name, cuisine);
        restaurant.setTagline(tagline);
        restaurant.setDescription(description);
        restaurant.setCity(city);
        restaurant.setAddressLine(addressLine);
        restaurant.setPhone(phone);
        restaurant.setRating(new BigDecimal(rating));
        restaurant.setDeliveryTimeMinutes(deliveryTimeMinutes);
        restaurant.setPriceForTwo(new BigDecimal(priceForTwo));
        restaurant.setImageKeyword(imageKeyword);
        restaurant.setActive(true);
        return restaurantRepository.save(restaurant);
    }

    private void dish(Restaurant restaurant, String name, MenuCategory category, String price,
                      boolean vegetarian, String description) {
        MenuItem item = new MenuItem(name, category, new BigDecimal(price), vegetarian, restaurant);
        item.setDescription(description);
        item.setAvailable(true);
        menuItemRepository.save(item);
    }

    private boolean alreadySeeded(String restaurantName) {
        return restaurantRepository.findByNameIgnoreCase(restaurantName).isPresent();
    }

    // ---------------------------------------------------------------- seeded restaurants

    private void seedDemandBiteBiryaniHouse() {
        final String name = "DemandBite Biryani House";
        if (alreadySeeded(name)) {
            return;
        }
        Restaurant restaurant = createRestaurant(
                name,
                "Slow-cooked dum biryani, Hyderabad style",
                "Our signature dum biryani is cooked in sealed handis with long-grain basmati, "
                        + "fresh spices and meat marinated for 12 hours.",
                "Biryani, Hyderabadi",
                "Hyderabad",
                "Road No. 12, Banjara Hills",
                "+91 90000 11001",
                "4.5", 35, "450", "biryani");

        dish(restaurant, "Hyderabadi Chicken Dum Biryani", MenuCategory.MAIN_COURSE, "320", false,
                "Chicken biryani with saffron, fried onions and mint raita");
        dish(restaurant, "Mutton Dum Biryani", MenuCategory.MAIN_COURSE, "420", false,
                "Tender mutton cooked on dum with aromatic spices");
        dish(restaurant, "Veg Dum Biryani", MenuCategory.MAIN_COURSE, "260", true,
                "Basmati rice layered with seasonal vegetables and cashews");
        dish(restaurant, "Chicken 65", MenuCategory.STARTER, "210", false,
                "Crispy curry-leaf chicken tossed with yogurt and red chilli");
        dish(restaurant, "Double Ka Meetha", MenuCategory.DESSERT, "120", true,
                "Hyderabadi bread pudding with khoya and dry fruits");
        dish(restaurant, "Mirchi Ka Salan", MenuCategory.STARTER, "90", true,
                "Peanut and sesame gravy with green chillies");
    }

    private void seedPizzaCorner() {
        final String name = "Pizza Corner";
        if (alreadySeeded(name)) {
            return;
        }
        Restaurant restaurant = createRestaurant(
                name,
                "Wood-fired pizzas in 30 minutes",
                "Hand-stretched dough fermented for 24 hours, baked in a wood-fired oven and "
                        + "delivered straight from the oven to your door.",
                "Pizza, Italian",
                "Bengaluru",
                "80 Feet Road, Koramangala 5th Block",
                "+91 90000 11002",
                "4.3", 30, "600", "pizza");

        dish(restaurant, "Margherita Pizza", MenuCategory.MAIN_COURSE, "249", true,
                "San Marzano tomato sauce, mozzarella and fresh basil");
        dish(restaurant, "Farmhouse Pizza", MenuCategory.MAIN_COURSE, "399", true,
                "Onion, capsicum, sweet corn, tomato and mushrooms");
        dish(restaurant, "Peri Peri Chicken Pizza", MenuCategory.MAIN_COURSE, "429", false,
                "Peri peri chicken, jalapenos and extra cheese");
        dish(restaurant, "Garlic Breadsticks", MenuCategory.STARTER, "149", true,
                "Butter-garlic breadsticks served with cheesy dip");
        dish(restaurant, "Choco Lava Cake", MenuCategory.DESSERT, "129", true,
                "Warm chocolate cake with a molten centre");
        dish(restaurant, "Cold Coffee", MenuCategory.BEVERAGE, "149", true,
                "Double-shot iced coffee blended with milk and ice cream");
    }

    private void seedSouthIndianKitchen() {
        final String name = "South Indian Kitchen";
        if (alreadySeeded(name)) {
            return;
        }
        Restaurant restaurant = createRestaurant(
                name,
                "Crispy dosas and filter coffee",
                "Traditional recipes from Tamil Nadu served with three chutneys and piping hot "
                        + "sambar, all day long.",
                "South Indian, Breakfast",
                "Chennai",
                "GN Chetty Road, T. Nagar",
                "+91 90000 11003",
                "4.6", 25, "300", "south-indian");

        dish(restaurant, "Masala Dosa", MenuCategory.MAIN_COURSE, "110", true,
                "Crispy rice crepe with spiced potato filling");
        dish(restaurant, "Ghee Podi Idli", MenuCategory.STARTER, "140", true,
                "Soft idlis tossed in gunpowder podi and ghee");
        dish(restaurant, "Medu Vada", MenuCategory.STARTER, "90", true,
                "Crispy urad dal doughnuts served with sambar");
        dish(restaurant, "Curd Rice", MenuCategory.MAIN_COURSE, "120", true,
                "Comforting curd rice tempered with curry leaves");
        dish(restaurant, "Rava Kesari", MenuCategory.DESSERT, "100", true,
                "Semolina pudding with ghee, cashews and raisins");
        dish(restaurant, "Filter Coffee", MenuCategory.BEVERAGE, "60", true,
                "Authentic South Indian filter coffee with frothy milk");
    }

    private void seedBurgerJunction() {
        final String name = "Burger Junction";
        if (alreadySeeded(name)) {
            return;
        }
        Restaurant restaurant = createRestaurant(
                name,
                "Loaded burgers and thick shakes",
                "Freshly grilled patties in toasted brioche buns with house-made sauces and "
                        + "hand-cut fries.",
                "Burgers, American",
                "Hyderabad",
                "Road No. 36, Jubilee Hills",
                "+91 90000 11004",
                "4.2", 28, "400", "burger");

        dish(restaurant, "Classic Chicken Burger", MenuCategory.MAIN_COURSE, "199", false,
                "Grilled chicken patty, lettuce, tomato and mayo");
        dish(restaurant, "Cheese Burst Veg Burger", MenuCategory.MAIN_COURSE, "179", true,
                "Crumb-fried veg patty with cheddar cheese burst");
        dish(restaurant, "Peri Peri Fries", MenuCategory.STARTER, "129", true,
                "Crispy fries tossed in peri peri seasoning");
        dish(restaurant, "Chicken Popcorn", MenuCategory.STARTER, "159", false,
                "Bite-sized crispy chicken with smoky dip");
        dish(restaurant, "Chocolate Thick Shake", MenuCategory.BEVERAGE, "179", true,
                "Belgian chocolate shake topped with whipped cream");
    }
}

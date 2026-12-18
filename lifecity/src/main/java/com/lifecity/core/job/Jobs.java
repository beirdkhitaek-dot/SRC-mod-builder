package com.lifecity.core.job;

import com.lifecity.core.job.JobDef.Category;
import com.lifecity.core.poi.PoiType;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** The 25 v1 careers. Stable ids are stored in saves. */
public final class Jobs {
    public static final String UNEMPLOYED = "unemployed";
    private static final Map<String, JobDef> ALL = new LinkedHashMap<>();
    private static void add(JobDef j) { ALL.put(j.id, j); }
    private static JobDef.Builder b(String id, String title, Category c, PoiType site, long wage) { return JobDef.builder(id, title, c, site, wage); }

    static {
        add(b("police_officer", "Police officer", Category.PUBLIC_SAFETY, PoiType.POLICE_STATION, 260).publicSector().rep(5).edu(Education.HIGH_SCHOOL)
            .license(License.FIREARM).skill(Skill.LAW, 0).trains(Skill.LAW).ranks("Cadet", "Officer", "Sergeant", "Lieutenant")
            .desc("Patrol the city, respond to calls and arrest suspects with handcuffs.").supply("lifecity:handcuffs", 1)
            .task(TaskKind.PATROL, "Patrol checkpoints", "", 3, 5, 30).task(TaskKind.RESPOND, "Respond to a disturbance call", "", 1, 2, 40)
            .task(TaskKind.MINIGAME, "File incident reports", "law", 2, 3, 20).build());
        add(b("detective", "Detective", Category.PUBLIC_SAFETY, PoiType.POLICE_STATION, 340).publicSector().rep(20).edu(Education.BACHELOR)
            .skill(Skill.LAW, 10).trains(Skill.LAW).ranks("Junior detective", "Detective", "Senior detective", "Chief detective")
            .desc("Investigate crime scenes, collect evidence and identify suspects.").supply("lifecity:notebook", 1)
            .task(TaskKind.INVESTIGATE, "Investigate crime scenes", "", 1, 3, 60).task(TaskKind.MINIGAME, "Analyse evidence", "law", 3, 4, 25).build());
        add(b("doctor", "Doctor", Category.HEALTH, PoiType.HOSPITAL, 380).publicSector().rep(10).edu(Education.MASTER).license(License.MEDICAL)
            .skill(Skill.MEDICAL, 5).trains(Skill.MEDICAL).ranks("Resident", "Physician", "Specialist", "Chief of medicine")
            .desc("Diagnose and treat patients admitted to the hospital.").supply("lifecity:medkit", 4)
            .task(TaskKind.TREAT, "Treat patients", "lifecity:medkit", 2, 4, 55).task(TaskKind.MINIGAME, "Diagnose cases", "medical", 2, 4, 25).build());
        add(b("nurse", "Nurse", Category.HEALTH, PoiType.HOSPITAL, 230).publicSector().edu(Education.VOCATIONAL).skill(Skill.MEDICAL, 0).trains(Skill.MEDICAL)
            .ranks("Trainee nurse", "Nurse", "Senior nurse", "Head nurse").desc("Look after patients: dress wounds and give care.").supply("lifecity:bandage", 8)
            .task(TaskKind.TREAT, "Treat patients", "lifecity:bandage", 3, 5, 35).task(TaskKind.MINIGAME, "Patient charts", "medical", 2, 3, 15).build());
        add(b("paramedic", "Paramedic", Category.HEALTH, PoiType.HOSPITAL, 250).publicSector().edu(Education.VOCATIONAL).license(License.DRIVER).trains(Skill.MEDICAL)
            .ranks("EMT trainee", "EMT", "Paramedic", "Chief paramedic").desc("Answer emergency calls and stabilise people on the scene.").supply("lifecity:medkit", 3)
            .task(TaskKind.RESPOND, "Respond to a medical emergency", "", 1, 2, 45).task(TaskKind.TREAT, "Stabilise patients", "lifecity:medkit", 1, 3, 40).build());
        add(b("firefighter", "Firefighter", Category.PUBLIC_SAFETY, PoiType.FIRE_STATION, 270).publicSector().rep(5).edu(Education.HIGH_SCHOOL).trains(Skill.OUTDOORS)
            .ranks("Probationary", "Firefighter", "Engineer", "Captain").desc("Put out fires and respond to rescue calls.").supply("lifecity:fire_extinguisher", 1)
            .task(TaskKind.EXTINGUISH, "Extinguish fires", "", 2, 4, 45).task(TaskKind.RESPOND, "Respond to an alarm", "", 1, 1, 30).build());
        add(b("mechanic", "Mechanic", Category.TRADES, PoiType.GARAGE, 210).edu(Education.VOCATIONAL).trains(Skill.TRADES).ranks("Apprentice", "Mechanic", "Senior mechanic", "Workshop lead")
            .desc("Repair damaged vehicles in the garage lot.").supply("lifecity:repair_kit", 4).task(TaskKind.REPAIR, "Repair vehicles", "lifecity:repair_kit", 2, 4, 45).build());
        add(b("taxi_driver", "Taxi driver", Category.TRANSPORT, PoiType.TAXI_STAND, 170).license(License.DRIVER).trains(Skill.DRIVING).noInterview()
            .ranks("Rookie driver", "Driver", "Senior driver", "Fleet driver").desc("Pick up passengers and drive them to their destination.")
            .task(TaskKind.TRANSPORT, "Drive passengers", "", 2, 4, 40).build());
        add(b("bus_driver", "Bus driver", Category.TRANSPORT, PoiType.BUS_DEPOT, 185).publicSector().license(License.COMMERCIAL).trains(Skill.DRIVING)
            .ranks("Trainee driver", "Bus driver", "Senior driver", "Route supervisor").desc("Drive a bus route through its stops on time.")
            .task(TaskKind.PATROL, "Drive the route stops", "route", 4, 6, 25).build());
        add(b("truck_driver", "Truck driver", Category.TRANSPORT, PoiType.DELIVERY_HUB, 205).license(License.COMMERCIAL).trains(Skill.DRIVING)
            .ranks("Local hauler", "Truck driver", "Long-haul driver", "Fleet captain").desc("Haul freight between depots.")
            .task(TaskKind.DELIVER, "Deliver freight loads", "freight", 2, 3, 55).build());
        add(b("delivery_worker", "Delivery worker", Category.TRANSPORT, PoiType.DELIVERY_HUB, 150).noInterview().trains(Skill.DRIVING)
            .ranks("Courier", "Senior courier", "Route lead", "Dispatcher").desc("Carry parcels to customers' doors.")
            .task(TaskKind.DELIVER, "Deliver parcels", "parcel", 3, 6, 25).build());
        add(b("construction_worker", "Construction worker", Category.TRADES, PoiType.CONSTRUCTION_SITE, 185).noInterview().trains(Skill.TRADES)
            .ranks("Labourer", "Builder", "Foreman", "Site manager").desc("Build structures on the site: place blocks where the plans say.").supply("minecraft:stone_bricks", 64)
            .task(TaskKind.PLACE_BLOCKS, "Lay blocks", "minecraft:stone_bricks", 32, 64, 50).build());
        add(b("security_guard", "Security guard", Category.PUBLIC_SAFETY, PoiType.MALL, 175).license(License.SECURITY).trains(Skill.LAW)
            .ranks("Guard", "Senior guard", "Shift supervisor", "Head of security").desc("Patrol a premises and respond to alarms.")
            .task(TaskKind.PATROL, "Patrol checkpoints", "", 3, 5, 25).task(TaskKind.RESPOND, "Respond to an alarm", "", 1, 2, 30).build());
        add(b("cashier", "Cashier", Category.RETAIL, PoiType.SUPERMARKET, 125).noInterview().trains(Skill.SERVICE)
            .ranks("Cashier", "Senior cashier", "Head cashier", "Floor lead").desc("Serve the customers who come to your till.")
            .task(TaskKind.SERVE, "Serve customers", "customer", 4, 8, 15).build());
        add(b("shop_manager", "Shop manager", Category.RETAIL, PoiType.SUPERMARKET, 250).rep(15).edu(Education.VOCATIONAL).skill(Skill.SERVICE, 8).trains(Skill.SERVICE)
            .ranks("Assistant manager", "Manager", "Area manager", "Regional manager").desc("Run the shop floor: serve customers and handle paperwork.")
            .task(TaskKind.SERVE, "Handle customers", "customer", 3, 5, 20).task(TaskKind.MINIGAME, "Stock and sales paperwork", "office", 3, 4, 20).build());
        add(b("restaurant_worker", "Restaurant worker", Category.FOOD, PoiType.RESTAURANT, 120).license(License.FOOD_HANDLER).noInterview().trains(Skill.SERVICE)
            .ranks("Server", "Senior server", "Head server", "Maitre d'").desc("Wait tables and serve diners.").task(TaskKind.SERVE, "Serve diners", "customer", 4, 8, 15).build());
        add(b("chef", "Chef", Category.FOOD, PoiType.RESTAURANT, 205).license(License.FOOD_HANDLER).edu(Education.VOCATIONAL).trains(Skill.SERVICE)
            .ranks("Commis chef", "Line cook", "Sous chef", "Head chef").desc("Cook meals and hand them in at the pass.")
            .task(TaskKind.HAND_IN, "Prepare dishes", "minecraft:cooked_beef", 4, 8, 20).build());
        add(b("farmer", "Farmer", Category.PRIMARY, PoiType.FARM, 140).noInterview().trains(Skill.OUTDOORS).ranks("Farmhand", "Farmer", "Senior farmer", "Farm manager")
            .desc("Harvest ripe crops and hand in the produce.").supply("minecraft:iron_hoe", 1)
            .task(TaskKind.BREAK_BLOCKS, "Harvest ripe crops", "minecraft:crops", 16, 32, 30).task(TaskKind.HAND_IN, "Deliver produce", "minecraft:wheat", 8, 16, 20).build());
        add(b("miner", "Miner", Category.PRIMARY, PoiType.MINE, 190).noInterview().trains(Skill.OUTDOORS).ranks("Miner", "Senior miner", "Shift boss", "Mine foreman")
            .desc("Dig ore out of the mine and hand it in.").supply("minecraft:iron_pickaxe", 1)
            .task(TaskKind.BREAK_BLOCKS, "Mine ore", "forge:ores", 12, 24, 45).build());
        add(b("factory_worker", "Factory worker", Category.INDUSTRY, PoiType.FACTORY, 155).noInterview().trains(Skill.TRADES).ranks("Operator", "Senior operator", "Line lead", "Plant supervisor")
            .desc("Feed the line: hand in raw materials and check parts.").task(TaskKind.HAND_IN, "Feed the line", "minecraft:iron_ingot", 8, 16, 25)
            .task(TaskKind.MINIGAME, "Quality checks", "industry", 2, 3, 15).build());
        add(b("office_employee", "Office employee", Category.OFFICE, PoiType.OFFICE, 165).edu(Education.HIGH_SCHOOL).trains(Skill.TECH).ranks("Clerk", "Analyst", "Senior analyst", "Office manager")
            .desc("Process paperwork and answer queries at your terminal.").task(TaskKind.MINIGAME, "Process paperwork", "office", 5, 8, 20).build());
        add(b("programmer", "Programmer", Category.OFFICE, PoiType.OFFICE, 330).edu(Education.BACHELOR).skill(Skill.TECH, 5).trains(Skill.TECH)
            .ranks("Junior developer", "Developer", "Senior developer", "Tech lead").desc("Find and fix bugs in code snippets.")
            .task(TaskKind.MINIGAME, "Fix bugs", "tech", 4, 7, 30).build());
        add(b("teacher", "Teacher", Category.EDUCATION, PoiType.SCHOOL, 215).publicSector().rep(5).edu(Education.BACHELOR).trains(Skill.SERVICE)
            .ranks("Teaching assistant", "Teacher", "Senior teacher", "Head teacher").desc("Teach lessons to students and mark their work.")
            .task(TaskKind.SERVE, "Help students", "student", 3, 6, 20).task(TaskKind.MINIGAME, "Mark homework", "teaching", 3, 5, 20).build());
        add(b("pilot", "Pilot", Category.TRANSPORT, PoiType.AIRPORT, 420).edu(Education.BACHELOR).license(License.PILOT).skill(Skill.FLYING, 5).trains(Skill.FLYING)
            .ranks("First officer", "Captain", "Senior captain", "Chief pilot").desc("Run the pre-flight checks, then fly the route by elytra.")
            .task(TaskKind.MINIGAME, "Pre-flight checklist", "aviation", 2, 3, 20).task(TaskKind.FLY_TO, "Fly the route", "", 2, 3, 70).build());
        add(b("business_owner", "Business owner", Category.BUSINESS, PoiType.OFFICE, 0).rep(10).trains(Skill.SERVICE).noInterview()
            .ranks("Founder", "Proprietor", "Entrepreneur", "Magnate").desc("Own and manage a business; your income is its profit (see the Business app).").build());
    }
    private Jobs() {}
    public static JobDef get(String id) { return id == null ? null : ALL.get(id.toLowerCase(Locale.ROOT)); }
    public static Collection<JobDef> all() { return Collections.unmodifiableCollection(ALL.values()); }
    public static Map<String, JobDef> map() { return Collections.unmodifiableMap(ALL); }
    public static boolean isEmployedId(String id) { return id != null && !id.isEmpty() && !id.equals(UNEMPLOYED) && ALL.containsKey(id); }
}

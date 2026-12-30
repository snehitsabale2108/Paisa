import {
  Baby, Bike, BookOpen, Briefcase, Bus, Camera, Car, Clapperboard, Coins, Dumbbell, Fuel, Gem, Gift, GraduationCap, HeartPulse, House,
  Landmark, Laptop, Music, PawPrint, Percent, Plane, Repeat, Shapes, ShoppingBag, ShoppingBasket, Sparkles, Tag, Target, Umbrella, Undo2,
  Utensils, Zap, type LucideIcon,
} from "lucide-react";

export const ICONS: Record<string, LucideIcon> = {
  utensils: Utensils, "shopping-basket": ShoppingBasket, bus: Bus, fuel: Fuel, "shopping-bag": ShoppingBag, zap: Zap, house: House,
  clapperboard: Clapperboard, "heart-pulse": HeartPulse, "graduation-cap": GraduationCap, plane: Plane, repeat: Repeat, sparkles: Sparkles,
  landmark: Landmark, gift: Gift, shapes: Shapes, briefcase: Briefcase, laptop: Laptop, percent: Percent, undo: Undo2, coins: Coins, tag: Tag,
  target: Target, umbrella: Umbrella, car: Car, baby: Baby, "paw-print": PawPrint, dumbbell: Dumbbell, music: Music, camera: Camera, gem: Gem,
  bike: Bike, book: BookOpen,
};
export const COLORS = ["marigold", "leaf", "sky", "brick", "rani", "teal", "indigo", "plum", "slate"] as const;

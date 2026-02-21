package ru.shokydo.cuttguns;

public enum ShootType {
    AUTO,
    SOLO,
    MULTI,
    CHARGE_AUTO,      // Зажатие ПКМ > Заряжен продолжает стрелять автоматически
    CHARGE_SOLO,      // Зажатие ПКМ -> Заряжен требует отпустить кнопку для выстрела
    CHARGE_MULTI,     // Зажатие ПКМ -> Заряжен требует отпустить кнопку для выстрела
    BULLET,
    FRACTION,
    ENERGY
}
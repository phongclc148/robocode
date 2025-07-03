package contest;

import robocode.*;
import static robocode.util.Utils.normalRelativeAngleDegrees;
import static robocode.util.Utils.normalRelativeAngle;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

public class Titan extends AdvancedRobot {
    private boolean movingForward = true;
    private double moveAngle = 45;
    private Map<String, ScannedRobotEvent> enemies = new HashMap<>();
    private String lockTarget = null;

    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        setColors(Color.DARK_GRAY, Color.BLACK, Color.RED);

        while (true) {
            // Luôn quét radar nếu chưa radar lock
            if (getOthers() > 1) {
                setTurnRadarRightRadians(Double.POSITIVE_INFINITY);
            }

            // Ưu tiên target bị lock hoặc gần nhất
            ScannedRobotEvent target = null;
            double minDistance = Double.MAX_VALUE;

            for (ScannedRobotEvent e : enemies.values()) {
                if (lockTarget != null && e.getName().equals(lockTarget)) {
                    target = e;
                    break;
                }
                if (e.getDistance() < minDistance) {
                    minDistance = e.getDistance();
                    target = e;
                }
            }

            if (target != null) {
                aimAndFire(target);
            }

            moveArcPattern();
            execute();
        }
    }

    public void onScannedRobot(ScannedRobotEvent e) {
        enemies.put(e.getName(), e);

        if (getOthers() == 1) {
            double radarTurn = normalRelativeAngleDegrees(getHeading() + e.getBearing() - getRadarHeading());
            setTurnRadarRight(radarTurn * 2); // Radar lock khi còn 1
        }

        if (lockTarget == null && e.getName().toLowerCase().contains("corner")) {
            lockTarget = e.getName();
        }
    }

    private void aimAndFire(ScannedRobotEvent e) {
        double absBearing = Math.toRadians(getHeading() + e.getBearing());
        double enemyX = getX() + e.getDistance() * Math.sin(absBearing);
        double enemyY = getY() + e.getDistance() * Math.cos(absBearing);
        double enemyHeading = Math.toRadians(e.getHeading());
        double enemyVelocity = e.getVelocity();

        double distance = e.getDistance();
        double bulletPower = (lockTarget != null && e.getName().equals(lockTarget)) ? 3 : Math.min(3, 400 / distance);
        bulletPower = distance < 200 ? 3 : bulletPower;

        double bulletSpeed = 20 - 3 * bulletPower;
        double time = distance / bulletSpeed;

        if (getOthers() == 1 && !e.getName().toLowerCase().contains("walls")) {
            time *= 1.1;
        }

        double futureX = enemyX + enemyVelocity * time * Math.sin(enemyHeading);
        double futureY = enemyY + enemyVelocity * time * Math.cos(enemyHeading);
        futureX = Math.max(18, Math.min(getBattleFieldWidth() - 18, futureX));
        futureY = Math.max(18, Math.min(getBattleFieldHeight() - 18, futureY));

        double angleToEnemy = Math.toDegrees(Math.atan2(futureX - getX(), futureY - getY()));
        double gunTurn = normalRelativeAngleDegrees(angleToEnemy - getGunHeading());

        setTurnGunRight(gunTurn);

        if (getGunHeat() == 0 && Math.abs(gunTurn) < 10) {
            setFire(bulletPower);
        }
    }

    private void moveArcPattern() {
        double margin = 150;
        double x = getX();
        double y = getY();
        double battlefieldWidth = getBattleFieldWidth();
        double battlefieldHeight = getBattleFieldHeight();

        boolean nearWall = x < margin || x > battlefieldWidth - margin || y < margin || y > battlefieldHeight - margin;
        if (nearWall) {
            moveAngle = -moveAngle;
        }

        setTurnRight(moveAngle);
        if (movingForward) {
            setAhead(100);
        } else {
            setBack(100);
        }
    }

    public void onHitWall(HitWallEvent e) {
        movingForward = !movingForward;
        moveAngle = -moveAngle;
    }

    public void onHitRobot(HitRobotEvent e) {
        if (!e.isMyFault()) {
            movingForward = !movingForward;
            moveAngle = -moveAngle;
        }
    }

    public void onHitByBullet(HitByBulletEvent e) {
        movingForward = !movingForward;
        moveAngle = -moveAngle;
    }

    public void onRobotDeath(RobotDeathEvent e) {
        enemies.remove(e.getName());
        if (lockTarget != null && e.getName().equals(lockTarget)) {
            lockTarget = null;
        }
    }
}

package contest;

import robocode.*;
import static robocode.util.Utils.normalRelativeAngleDegrees;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.*;

public class Titan extends AdvancedRobot {
    private Map<String, ScannedRobotEvent> enemies = new HashMap<>();
    private Random rand = new Random();
    private long lastTurnWall = 0;

    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        setColors(Color.DARK_GRAY, Color.BLACK, Color.RED);

        while (true) {
            setTurnRadarRightRadians(Double.POSITIVE_INFINITY);

            ScannedRobotEvent target = null;
            double minDist = Double.MAX_VALUE;
            for (ScannedRobotEvent e : enemies.values()) {
                if (e.getDistance() < minDist) {
                    minDist = e.getDistance();
                    target = e;
                }
            }
            if (target != null)
                doLinearTargeting(target);

            smartMove();
            execute();
        }
    }

    public void onScannedRobot(ScannedRobotEvent e) {
        enemies.put(e.getName(), e);
        double absBearingRad = Math.toRadians(getHeading() + e.getBearing());
        double radarTurn = absBearingRad - getRadarHeadingRadians();
        setTurnRadarRight(2 * radarTurn); // lock radar
    }

    public void onRobotDeath(RobotDeathEvent e) {
        enemies.remove(e.getName());
    }

    private void doLinearTargeting(ScannedRobotEvent e) {
        double bulletPower = getEnergy() > 20 ? 2.5 : 1.2;
        double bulletSpeed = 20 - 3 * bulletPower;
        double myX = getX(), myY = getY();
        double absBearing = Math.toRadians(getHeading() + e.getBearing());
        double enemyX = myX + e.getDistance() * Math.sin(absBearing);
        double enemyY = myY + e.getDistance() * Math.cos(absBearing);
        double enemyHeading = Math.toRadians(e.getHeading());
        double enemyVelocity = e.getVelocity();

        double predX = enemyX, predY = enemyY;
        int time = 0;
        while ((++time) * bulletSpeed < Point2D.distance(myX, myY, predX, predY)) {
            predX += Math.sin(enemyHeading) * enemyVelocity;
            predY += Math.cos(enemyHeading) * enemyVelocity;
            predX = Math.max(18, Math.min(getBattleFieldWidth() - 18, predX));
            predY = Math.max(18, Math.min(getBattleFieldHeight() - 18, predY));
        }

        double angle = Math.toDegrees(Math.atan2(predX - myX, predY - myY));
        double gunTurn = normalRelativeAngleDegrees(angle - getGunHeading());
        setTurnGunRight(gunTurn);
        if (getGunHeat() == 0 && Math.abs(gunTurn) < 6)
            setFire(bulletPower);
    }

    private void smartMove() {
        double x = getX(), y = getY();
        double bfW = getBattleFieldWidth(), bfH = getBattleFieldHeight();
        double margin = 150;
        boolean nearWall = x < margin || x > bfW - margin || y < margin || y > bfH - margin;

        // Nếu sát tường hoặc lâu không đổi hướng, đổi hướng mạnh và random tiến/lùi
        if (nearWall || (getTime() - lastTurnWall < 20)) {
            lastTurnWall = getTime();
            setTurnRight(rand.nextInt(120) + 90); // quay 90-210 độ
            setAhead(-80 - rand.nextInt(60));     // lùi random
        } else {
            // Di chuyển ngẫu nhiên trong vùng an toàn
            if (rand.nextInt(5) == 0) { // cứ khoảng 5 tick random hướng
                setTurnRight(rand.nextInt(60) - 30); // -30 đến +30 độ
                setAhead(100 + rand.nextInt(120));   // tiến random
            }
        }
    }
}
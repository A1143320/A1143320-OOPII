import javax.swing.*;
import java.awt.*;

public class homework3 extends JPanel {

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // 1. 天空與草地：用 fillRect 把畫面上半部塗成天藍色、下半部塗成綠色
        g.setColor(new Color(135, 206, 235)); // 天藍色
        g.fillRect(0, 0, 500, 310);

        g.setColor(new Color(76, 175, 80)); // 草地綠色
        g.fillRect(0, 310, 500, 90);

        // 2. 太陽：右上角黃色正圓 + 8 條光芒 (搭配 for 迴圈與 Math.cos, Math.sin)
        int sunCenterX = 415;
        int sunCenterY = 75;
        int sunRadius = 38;

        g.setColor(Color.YELLOW);
        g.fillOval(sunCenterX - sunRadius, sunCenterY - sunRadius, sunRadius * 2, sunRadius * 2);

        // 畫 8 條光芒（上下左右與四個斜角，與範例圖一致）
        int numRays = 8;
        int innerR = 46;
        int outerR = 66;
        for (int i = 0; i < numRays; i++) {
            double angle = Math.toRadians(i * (360.0 / numRays));
            int x1 = (int) (sunCenterX + innerR * Math.cos(angle));
            int y1 = (int) (sunCenterY + innerR * Math.sin(angle));
            int x2 = (int) (sunCenterX + outerR * Math.cos(angle));
            int y2 = (int) (sunCenterY + outerR * Math.sin(angle));
            g.drawLine(x1, y1, x2, y2);
        }

        // 3. 雲朵：左上角由至少 3 個互相重疊的白色 fillOval 組成
        g.setColor(Color.WHITE);
        g.fillOval(60, 55, 75, 48);
        g.fillOval(98, 40, 82, 58);
        g.fillOval(142, 55, 75, 48);

        // 4. 房屋主體：用 fillRect + drawRect
        int houseX = 150;
        int houseY = 185;
        int houseW = 200;
        int houseH = 155;

        g.setColor(new Color(248, 222, 180)); // 暖米黃色牆面
        g.fillRect(houseX, houseY, houseW, houseH);
        g.setColor(Color.BLACK); // 黑色外框
        g.drawRect(houseX, houseY, houseW, houseH);

        // 5. 屋頂：只能用 drawLine 畫出紅色空心三角形（三條線段）
        g.setColor(Color.RED);
        int roofLeftX = 130, roofLeftY = 185;
        int roofRightX = 370, roofRightY = 185;
        int roofTopX = 250, roofTopY = 95;

        g.drawLine(roofLeftX, roofLeftY, roofTopX, roofTopY);     // 左斜邊
        g.drawLine(roofTopX, roofTopY, roofRightX, roofRightY);   // 右斜邊
        g.drawLine(roofLeftX, roofLeftY, roofRightX, roofRightY); // 底邊

        // 6. 門：底部置中咖啡色 fillRoundRect，右側金色小圓點門把 fillOval
        int doorX = 225;
        int doorY = 260;
        int doorW = 50;
        int doorH = 80;

        g.setColor(new Color(121, 68, 24)); // 深咖啡色木門
        g.fillRoundRect(doorX, doorY, doorW, doorH, 16, 16);

        g.setColor(Color.YELLOW); // 黃色門把
        g.fillOval(doorX + 36, doorY + 40, 8, 8);

        // 7. 窗戶：左右各 1 扇白底黑框十字窗（fillRect + drawRect + drawLine）
        drawWindow(g, 170, 210, 46, 46); // 左窗戶
        drawWindow(g, 284, 210, 46, 46); // 右窗戶

        // 8. 用 g.drawString("學號 姓名", x, y) 在畫面角落簽名
        g.setColor(Color.WHITE);
        g.setFont(new Font("微軟正黑體", Font.BOLD, 15));
        g.drawString("A1143320 李宥蓁", 355, 382);
    }

    // 輔助方法：繪製單扇白底十字窗戶
    private void drawWindow(Graphics g, int x, int y, int width, int height) {
        g.setColor(Color.WHITE); // 白色玻璃底色
        g.fillRect(x, y, width, height);

        g.setColor(Color.BLACK); // 黑色外框與十字線
        g.drawRect(x, y, width, height);
        g.drawLine(x + width / 2, y, x + width / 2, y + height); // 垂直中線
        g.drawLine(x, y + height / 2, x + width, y + height / 2); // 水平中線
    }

    public static void main(String[] args) {
        JFrame frame = new JFrame("我的小房子");
        homework3 canvas = new homework3();
        canvas.setPreferredSize(new Dimension(500, 400)); // 嚴格設定畫布大小 500x400

        frame.add(canvas);
        frame.pack();
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
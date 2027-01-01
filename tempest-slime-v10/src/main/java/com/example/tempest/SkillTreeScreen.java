package com.example.tempest;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import static com.example.tempest.Skill.*;

public class SkillTreeScreen extends Screen {
    private static final Skill[][] GROUPS = {
        {GREAT_SAGE, WATER_BLADE, WATER_JET, MEGIDDO, BLACK_FLAME, BLACK_LIGHTNING, PARALYSIS_BREATH, BARRIER},
        {PREDATOR, SHADOW_MOTION, STICKY_STEEL_THREAD, MAGIC_FLIGHT, BEELZEBUTH, RECOVERY},
        {VITALITY, MIGHT, SWIFTNESS, LEAP, TOUGHNESS}
    };
    private static final String[] TABS = {"Great Sage", "Predator", "Body"};
    private static final int[] COLORS = {0xFF62E8FF, 0xFFC299FF, 0xFF6AE8BB};
    private static final int WHITE = 0xFFF0F8FF, MUTED = 0xFF97AFC9, GOLD = 0xFFFFD381;
    private static final int W = 424, H = 310;
    private int page;

    public SkillTreeScreen() {
        super(Component.literal("Skill Tree"));
    }

    private float scale() { return Math.min(width / (W + 8f), height / (H + 8f)); }
    private double localX(double x) { return (x - width * .5) / scale() + W / 2; }
    private double localY(double y) { return (y - height * .5) / scale() + H / 2; }
    private static int depth(Skill s) { return s.parent() == null ? 0 : 1 + depth(s.parent()); }
    private static int x(Skill s, int t) { return t == 0 ? 24 + depth(s) * 14 : 184 + t * 34; }
    private int y(int row) { return 174 + (2 * row + 1 - GROUPS[page].length) * 14; }

    private record Node(Skill skill, int tier) {
        boolean owned() { return TempestClient.state.unlocked().contains("," + skill.name() + ":" + tier + ","); }
        Node previous() {
            if (tier > 0) return new Node(skill, tier - 1);
            return skill.parent() == null ? null : new Node(skill.parent(), 0);
        }
        boolean ready() {
            Node prev = previous();
            return !owned() && (prev == null || prev.owned()) && TempestClient.state.points() >= skill.cost(tier);
        }
    }

    private Node hit(double mx, double my) {
        Skill[] skills = GROUPS[page];
        for (int i = 0; i < skills.length; i++) {
            if (Math.abs(my - y(i)) > 11) continue;
            Skill s = skills[i];
            for (int t = 0; t <= s.upgrades().length; t++)
                if (Math.abs(mx - x(s,t)) <= 11) return new Node(s,t);
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != 0) return false;
        double mx = localX(event.x()), my = localY(event.y());
        if (mx >= 394 && mx < 416 && my >= 5 && my < 26) onClose();
        else if (my >= 32 && my < 53 && mx >= 8 && mx < 416) page = (int)(mx - 8) / 136;
        else {
            Node node = hit(mx,my);
            if (node != null && node.ready()) TempestClient.send(Keys.UNLOCK + node.skill.ordinal() * 7 + node.tier);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        page = Math.floorMod(page - (int)Math.signum(vertical), GROUPS.length);
        return true;
    }

    private static void tile(GuiGraphicsExtractor g, int x, int y, int r, int c) {
        g.fill(x-r+3,y-r,x+r-3,y+r,c);
        for (int d = 0; d < 3; d++) {
            g.fill(x-r+d,y-r+3-d,x-r+d+1,y+r-3+d,c);
            g.fill(x+r-d-1,y-r+3-d,x+r-d,y+r-3+d,c);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        double mx = localX(mouseX), my = localY(mouseY);
        Node hover = hit(mx,my);
        int accent = COLORS[page];
        g.fill(0,0,width,height,0xE0040913);
        g.pose().pushMatrix();
        g.pose().translate((width-W*scale())/2, (height-H*scale())/2);
        g.pose().scale(scale(),scale());
        g.fill(0,0,W,H,0xFF30435F);
        g.fill(1,1,W-1,H-1,0xFF091322);
        Sigils.draw(g,"MEGIDDO",18,16,accent);
        g.text(font,"SKILL TREE",32,12,WHITE,false);
        String points = TempestClient.state.points() + " SP";
        g.text(font,points,381-font.width(points),12,GOLD,false);
        tile(g,405,16,10,mx>=394 && mx<416 && my>=5 && my<26 ? 0xFF943F60 : 0xFF1D3048);
        g.centeredText(font,"X",405,12,WHITE);
        for (int i=0; i<3; i++) {
            int left = 8+i*136;
            boolean lit = i==page || (mx>=left && mx<left+136 && my>=32 && my<53);
            g.fill(left,32,left+134,53,lit ? 0xFF203650 : 0xFF111F33);
            if (i==page) g.fill(left,51,left+134,53,accent);
            g.centeredText(font,TABS[i],left+67,38,lit ? COLORS[i] : MUTED);
        }
        Skill[] skills = GROUPS[page];
        for (int i=0; i<skills.length; i++) {
            Skill s=skills[i];
            int cy=y(i);
            boolean focus=hover!=null && hover.skill==s;
            g.fill(8,cy-13,416,cy+13,focus ? 0xFF1B3049 : i%2==0 ? 0xFF101F33 : 0xFF0D192B);
        }
        for (int i=0; i<skills.length; i++) {
            Skill s=skills[i];
            int cy=y(i), start=x(s,0);
            if (s.parent()!=null) {
                int px=x(s.parent(),0), p=i-1;
                while (skills[p]!=s.parent()) p--;
                int line=new Node(s.parent(),0).owned() ? accent : 0xFF415573;
                g.fill(px,y(p)+11,px+1,cy+1,line);
                g.fill(px,cy,start,cy+1,line);
            }
            g.text(font,s.title,start+16,cy-4,new Node(s,0).owned()?accent:WHITE,false);
            Upgrade[] upgrades=s.upgrades();
            for (int t=0; t<=upgrades.length; t++) {
                Node n=new Node(s,t);
                int cx=x(s,t);
                boolean owned=n.owned(), ready=n.ready(), hot=n.equals(hover);
                int edge=owned?accent:ready?GOLD:0xFF39506C;
                if (t>0) g.fill(t==1?187:cx-34+10,cy,cx-10,cy+1,edge);
                tile(g,cx,cy,11,hot?WHITE:edge);
                tile(g,cx,cy,hot?9:10,owned?accent:ready?0xFF352B25:0xFF142239);
                Sigils.draw(g,t==0?s.name():upgrades[t-1].name(),cx,cy,owned?0xFF092037:ready?GOLD:hot?WHITE:MUTED);
            }
        }
        g.fill(8,289,416,290,0xFF243851);
        g.text(font,"Learned",14,296,accent,false);
        g.text(font,"Available",78,296,GOLD,false);
        g.text(font,"Locked",147,296,MUTED,false);
        g.text(font,"Click to learn  /  Scroll tabs",231,296,MUTED,false);
        g.pose().popMatrix();
        super.extractRenderState(g,mouseX,mouseY,delta);
        if (hover!=null) {
            Skill s=hover.skill;
            int t=hover.tier;
            String text=s.title;
            if (t==0) {
                text+="\n"+s.description;
                if (!s.passive()) text+="\n"+s.magicules+" magicules"+(s.held?" per second":"");
            } else {
                Upgrade u=s.upgrades()[t-1];
                text+=" / "+u.title+" "+t+"\n"+u.description;
            }
            Node prev=hover.previous();
            if (hover.owned()) text+="\nLearned";
            else {
                text+="\nCost  "+s.cost(t)+" SP";
                if (prev!=null && !prev.owned()) text+="\nRequires "+prev.skill.title+(prev.tier>0?" tier "+prev.tier:"");
                else text+=hover.ready()?"  /  Click to learn":"  /  Need more SP";
            }
            g.setTooltipForNextFrame(font,font.split(Component.literal(text),180),mouseX,mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

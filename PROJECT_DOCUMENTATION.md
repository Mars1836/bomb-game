# PrivateBoom - Game Documentation

## Tổng quan
**PrivateBoom** là một game 2D platformer được phát triển bằng LibGDX framework. Game có chủ đề hải tặc với nhân vật chính là một cướp biển có thể nhảy, đặt bom và chiến đấu với các enemy khác nhau.

## Cấu trúc Project

### 1. Cấu hình Build System
- **`build.gradle`**: File cấu hình Gradle chính cho toàn bộ project
- **`settings.gradle`**: Định nghĩa các subprojects (lwjgl3, core, android)
- **`gradle.properties`**: Các thuộc tính Gradle
- **`gradlew`, `gradlew.bat`, `gradlew.ps1`**: Gradle wrapper scripts

### 2. Platforms
- **`core/`**: Module chính chứa logic game được chia sẻ giữa các platform
- **`lwjgl3/`**: Desktop platform sử dụng LWJGL3
- **`android/`**: Android mobile platform

### 3. Assets
- **`assets/`**: Thư mục chứa tất cả tài nguyên game
  - `add/`: Các icon và sprite cho UI
  - `audio/`: Nhạc nền và âm thanh
  - `map/`: Các file bản đồ TMX
  - `Pirate Bomb/`: Sprites và animations của nhân vật

## Core Game Logic

### 1. Entry Point
**`Main.java`**
- Class chính kế thừa từ `Game` của LibGDX
- Quản lý lifecycle của game và chuyển đổi giữa các Screen
- Khởi tạo với `MenuScreen` làm màn hình đầu tiên

### 2. Screen Management
**`MenuScreen.java`**
- Màn hình menu chính với các nút:
  - Start Game: Chuyển đến MapSelectionScreen
  - Instructions: Hiển thị hướng dẫn chơi
  - Exit: Thoát game
- Sử dụng UI components của LibGDX Scene2D

**`MapSelectionScreen.java`**
- Màn hình chọn bản đồ
- Hiển thị 3 bản đồ khác nhau
- Cho phép người chơi chọn map để chơi

**`GameScreen.java`**
- Màn hình gameplay chính (968 dòng code)
- Quản lý:
  - Player, enemies, bombs
  - Camera system (world + UI)
  - Input handling (keyboard + touch)
  - UI elements (joystick, buttons)
  - Game state (pause, audio toggle)
  - Collision detection và physics

### 3. Core Game Objects

#### Player System - Cơ chế chi tiết
**`Player.java`** (558 dòng)

**🎮 Movement Mechanics:**
- **Horizontal Movement:** Tốc độ 300px/s (có thể điều chỉnh)
- **Jump Physics:** 
  - Lực nhảy: 220px
  - Reset vertical velocity trước khi nhảy để tránh nhảy chồng chất
  - Chỉ nhảy được khi `isOnGround = true` và `canJump = true`
  - `canJump` được reset khi chạm đất
- **Gravity & Physics:** Tích hợp Box2D với tỷ lệ 64px = 1m
- **Boundary Detection:** Không thể di chuyển ra ngoài màn hình

**💣 Bomb System:**
- **Cooldown:** 0.7 giây giữa các lần đặt bom
- **Bomb Charging:**
  - Giữ nút bom để tăng lực ném (0.8s để full charge)
  - Visual feedback với `bombCharge01` (0.0 - 1.0)
  - Lực ném tối thiểu: 100px/s, tối đa: 400px/s
- **Chain Reaction:** Bom nổ có thể kích nổ bom khác trong bán kính
- **Bomb Limit:** 999 bombs (unlimited cho testing)

**❤️ Health & Damage:**
- **Health:** 100 HP tối đa
- **Knockback System:** 
  - Lock thời gian `knockbackLockSeconds` khi bị tấn công
  - Không thể điều khiển trong thời gian knockback
  - Physics impulse đẩy nhân vật ra xa
- **Death Conditions:**
  - Health = 0: Chuyển sang trạng thái DEAD
  - Rơi xuống kill zone: Y < -64px (2 tiles)
  - Animation sequence: DEAD → DISAPPEARED

**🎨 Animation States:**
- **IDLE:** Đứng yên
- **RUN:** Di chuyển với `velocity.x > 0.1`
- **JUMP:** Nhảy lên với `velocity.y > 0`
- **FALL:** Rơi xuống với `velocity.y < 0`
- **HIT:** Bị tấn công (0.9s)
- **DEAD:** Chết (1.0s)
- **DISAPPEARED:** Biến mất hoàn toàn

**🎯 Input Handling:**
- **Desktop:** WASD/Arrow (move) + Space (jump) + X (bomb)
- **Mobile:** Virtual joystick + touch buttons
- **Bomb Charging:** Giữ nút bom để charge, thả để ném

#### Enemy System - Cơ chế AI chi tiết

**🤖 AI Architecture:**
- **Interface `BotAI`:** Định nghĩa method `update()` cho tất cả AI behaviors
- **Tất cả enemies đều sử dụng `FollowAI`** (PatrolAI đã bị xóa)

**🎯 FollowAI Mechanics (`FollowAI.java`):**
- **Detection Range:** 400px phạm vi phát hiện player
- **Stop Distance:** 24px - dừng lại khi đủ gần player
- **Movement Logic:**
  - Tính toán khoảng cách từ bot center đến player
  - Chỉ di chuyển khi trong phạm vi detection
  - Chuyển đổi hướng dựa trên vị trí player
- **Obstacle Avoidance:**
  - **Wall Detection:** Probe 2px phía trước để phát hiện tường
  - **Ground Detection:** Kiểm tra 3 điểm phía trước (0px, 16px, 32px)
  - **Jump Mechanism:** Nhảy với tốc độ 5.0 m/s khi gặp chướng ngại vật
  - **Jump Cooldown:** 0.25s giữa các lần nhảy
- **Facing Logic:**
  - **Hysteresis:** Threshold 12px để tránh flip-flop
  - **Lock Time:** 0.45s khóa hướng sau khi thay đổi
- **Physics Integration:** Chuyển đổi pixel/s sang m/s (64px = 1m)

**🥒 EnemyCucumber (436 dòng):**
- **Basic Enemy:** Sử dụng FollowAI cơ bản
- **Health System:** 50 HP, có thể bị tiêu diệt bởi bomb
- **Animation:** Sprite riêng với animation manager
- **Speed:** 180px/s (nhanh nhất)
- **Special Ability:** **BOMB BLOWING** - Thổi tắt bom của player

**🏴‍☠️ EnemyBaldPirate (355 dòng):**
- **Advanced Enemy:** AI phức tạp hơn Cucumber
- **Health System:** 50 HP, tương tự Cucumber
- **Speed:** 110px/s (chậm hơn Cucumber)
- **Special Ability:** **BOMB CHASING** - Ưu tiên đuổi theo bom thay vì player

**🐋 EnemyWhale (293 dòng):**
- **Boss Enemy:** Enemy mạnh nhất
- **Health System:** 60 HP (cao nhất)
- **Speed:** 90px/s (chậm nhất)
- **Special Ability:** **BOMB SWALLOWING** - Nuốt bom của player

### 🎯 **Kỹ Năng Đặc Biệt Chi Tiết:**

#### 🥒 **EnemyCucumber - Bomb Blowing Logic:**

```java
// Kỹ năng: Thổi tắt bom của player
private void checkBombBlowing(java.util.List<Bomb> bombs) {
    // 1. Tìm bom gần nhất trong phạm vi 200px
    Bomb nearestBomb = findNearestStationaryBomb(bombs);
    
    if (nearestBomb != null) {
        targetBomb = nearestBomb;
        Vector2 myCenter = new Vector2(position.x + bounds.width / 2f, position.y + bounds.height / 2f);
        float distance = myCenter.dst(bombPos);
        
        // 2. Nếu bom trong phạm vi 40px, thổi tắt NGAY LẬP TỨC
        if (distance <= BOMB_BLOW_RANGE) { // 40px
            blowBomb(bombs);
        }
    }
}

private void blowBomb(java.util.List<Bomb> bombs) {
    // 3. Thổi tắt tất cả bom trong phạm vi 40px
    for (Bomb bomb : bombs) {
        if (bomb.getCurrentState() == Bomb.BombState.ON && !bomb.isBlown()) {
            Vector2 bombPos = bomb.getPosition();
            float distance = myCenter.dst(new Vector2(bombCenterX, bombCenterY));
            
            if (distance <= BOMB_BLOW_RANGE) {
                bomb.setBlown(true); // Đánh dấu bom bị thổi tắt
            }
        }
    }
    
    // 4. Hiệu ứng thổi và cooldown
    bombBlowTimer = BOMB_BLOW_DURATION; // 0.5s animation
    bombBlowCooldown = BOMB_BLOW_COOLDOWN; // 3s cooldown
}
```

**🎮 Cơ chế hoạt động:**
- **Detection Range:** 200px phạm vi phát hiện bom
- **Blow Range:** 40px phạm vi thổi tắt
- **Priority:** Ưu tiên cao hơn việc tấn công player
- **Animation:** 0.5s animation thổi, 3s cooldown
- **Effect:** Bom bị thổi tắt không thể nổ, có thể reignite

#### 🏴‍☠️ **EnemyBaldPirate - Bomb Chasing Logic:**

```java
// Kỹ năng: Ưu tiên đuổi theo bom thay vì player
public void prioritizeBombs(java.util.List<Bomb> bombs) {
    // 1. Tìm bom gần nhất trong phạm vi 150px
    Bomb nearestBomb = findNearestBomb(bombs);
    
    if (nearestBomb != null) {
        // 2. Chuyển target từ player sang bom
        Vector2 bombCenter = new Vector2(nearestBomb.getPosition().x + 24f, nearestBomb.getPosition().y + 24f);
        bombChaseTarget = bombCenter;
        
        // 3. FollowAI sẽ đuổi theo bom thay vì player
        if (ai instanceof FollowAI) {
            ((FollowAI) ai).setPlayerPosition(bombChaseTarget);
        }
    } else {
        bombChaseTarget = null; // Quay lại đuổi player
    }
}
```

**🎮 Cơ chế hoạt động:**
- **Detection Range:** 150px phạm vi phát hiện bom
- **Priority:** Bom > Player (khi có bom gần)
- **Behavior:** Chuyển đổi target động giữa bom và player
- **Strategy:** Làm gián đoạn chiến thuật đặt bom của player

#### 🐋 **EnemyWhale - Bomb Swallowing Logic:**

```java
// Kỹ năng: Nuốt bom của player
public void applyBombs(java.util.List<Bomb> bombs) {
    if (stunTimer <= 0f) {
        for (Bomb b : bombs) {
            Vector2 bp = b.getPosition();
            float bx = bp.x + 24f;
            float by = bp.y + 24f;
            float cx = position.x + bounds.width * 0.5f;
            float cy = position.y + bounds.height * 0.5f;
            
            // 1. Kiểm tra khoảng cách và trạng thái bom
            float dist = (float)Math.sqrt(dx*dx + dy*dy);
            if (swallowCooldown <= 0f && dist <= SWALLOW_RANGE_PX && // 50px range
                b.getCurrentState() == Bomb.BombState.ON && 
                b.isStationary() && !b.isBlown()) {
                
                // 2. Xoay mặt về phía bom
                facingRight = bx >= cx;
                
                // 3. Dừng di chuyển và chơi animation nuốt
                if (body != null) body.setLinearVelocity(0f, body.getLinearVelocity().y);
                swallowTimer = 0.5f; // Animation nuốt
                swallowCooldown = SWALLOW_COOLDOWN; // 5s cooldown
                
                // 4. Xóa bom khỏi game (bom bị nuốt)
                bomb.setExploded(true);
                break;
            }
        }
    }
}
```

**🎮 Cơ chế hoạt động:**
- **Swallow Range:** 50px phạm vi nuốt
- **Conditions:** Bom phải ON, stationary, không blown
- **Animation:** 0.5s animation nuốt
- **Cooldown:** 5s giữa các lần nuốt
- **Effect:** Bom bị xóa hoàn toàn khỏi game

### ⚔️ **Attack System Logic:**

#### 🎯 **Universal Attack Mechanics (Tất cả Enemy):**

```java
// Attack State Machine cho tất cả enemy types
public enum AttackState {
    IDLE,           // Không tấn công
    WINDUP,         // Chuẩn bị tấn công (0.5s)
    ATTACKING,      // Đang tấn công (0.6s)
    COOLDOWN        // Nghỉ ngơi (1.6s)
}

// Attack Logic chung
private void tryStartAttack(Vector2 playerCenter) {
    float botCenterX = position.x + bounds.width * 0.5f;
    float dx = playerCenter.x - botCenterX;
    float dy = playerCenter.y - (position.y + bounds.height * 0.5f);
    
    boolean inHorizontal = Math.abs(dx) <= ATTACK_RANGE_PX; // 28px
    boolean inVertical = Math.abs(dy) <= (bounds.height * 0.6f);
    
    // Bắt đầu windup nếu trong tầm tấn công
    if (attackCooldown <= 0f && attackTimer <= 0f && 
        inHorizontal && inVertical && !preparingAttack && attackWindup <= 0f) {
        
        preparingAttack = true;
        attackWindup = ATTACK_WINDUP; // 0.5s
    }
}

// Damage Application
private void applyAttackDamage(Vector2 playerPos) {
    if (attackElapsed >= ATTACK_WINDUP && !dealtThisAttack) {
        // Apply 25 damage to player
        player.takeDamage(ATTACK_DAMAGE);
        dealtThisAttack = true;
        
        // Start attack cooldown
        attackCooldown = ATTACK_COOLDOWN; // 1.6s
    }
}
```

#### 🎮 **Attack Parameters:**

| Enemy Type | Attack Range | Windup Time | Attack Duration | Cooldown | Damage |
|------------|--------------|-------------|-----------------|----------|--------|
| **Cucumber** | 28px | 0.5s | 0.6s | 1.6s | 25 HP |
| **BaldPirate** | 28px | 0.5s | 0.6s | 1.6s | 25 HP |
| **Whale** | 28px | 0.5s | 0.6s | 1.6s | 25 HP |

### 🧠 **State Management System:**

#### 📊 **Enemy State Machine:**

```java
public enum State { 
    IDLE,    // Đứng yên
    RUN,     // Chạy theo player
    JUMP,    // Đang nhảy
    FALL,    // Đang rơi
    HIT,     // Bị tấn công
    DEAD     // Đã chết
}

// State Transition Logic
private void updateState() {
    Vector2 velocity = getVelocity();
    
    if (health <= 0) {
        state = State.DEAD;
    } else if (hitTimer > 0f) {
        state = State.HIT;
    } else if (velocity.y > 0.1f) {
        state = State.JUMP;
    } else if (velocity.y < -0.1f) {
        state = State.FALL;
    } else if (Math.abs(velocity.x) > 0.1f) {
        state = State.RUN;
    } else {
        state = State.IDLE;
    }
}
```

#### 🎯 **Priority System:**

```java
// Enemy Behavior Priority (từ cao đến thấp)
1. STUNNED          // Bị stun bởi player explosion skill
2. KNOCKBACK        // Bị đẩy bởi bomb explosion
3. SPECIAL ABILITY  // Kỹ năng đặc biệt (blow/swallow/chase bomb)
4. ATTACK           // Tấn công player
5. CHASE            // Đuổi theo player/bomb
6. IDLE             // Đứng yên
```

**🧠 AI Decision Making Process:**
1. **Update Timers:** Giảm jump cooldown và face lock timer
2. **Player Detection:** Kiểm tra player trong phạm vi 400px
3. **Distance Calculation:** Tính toán khoảng cách và hướng
4. **Movement Decision:** Di chuyển về phía player hoặc dừng
5. **Obstacle Check:** Probe phía trước để phát hiện chướng ngại vật
6. **Jump Decision:** Nhảy nếu gặp tường, không nhảy nếu không có đất
7. **Physics Apply:** Áp dụng velocity vào Box2D body

### 🏗️ **Enemy AI Architecture Overview:**

#### 🔧 **Component-Based Design:**

```java
// Mỗi Enemy có các components:
public class EnemyBase {
    private BotAI ai;                    // AI behavior logic
    private EnemyAnimationManager anim;  // Animation system
    private Body body;                   // Physics body
    private Health health;               // Health system
    private AttackSystem attack;         // Attack mechanics
    private SpecialAbility ability;      // Unique special ability
}

// AI Interface
public interface BotAI {
    boolean update(float delta, TileMap tileMap, Vector2 position, 
                   Rectangle bounds, Body body, boolean facingRight, float speed);
}
```

#### 🎯 **Enemy Comparison Table:**

| Feature | Cucumber | BaldPirate | Whale |
|---------|----------|------------|-------|
| **Health** | 50 HP | 50 HP | 60 HP |
| **Speed** | 180px/s | 110px/s | 90px/s |
| **Attack Range** | 28px | 28px | 28px |
| **Special Ability** | Bomb Blowing | Bomb Chasing | Bomb Swallowing |
| **Detection Range** | 200px (bomb) | 150px (bomb) | 50px (bomb) |
| **Ability Range** | 40px (blow) | N/A (chase) | 50px (swallow) |
| **Cooldown** | 3s | N/A | 5s |
| **Priority** | High (bomb) | Medium (bomb) | Low (bomb) |

#### 🧠 **AI Decision Tree:**

```java
// Enemy Update Logic Flow
public void update(float delta, Vector2 playerPos, List<Bomb> bombs) {
    // 1. Update timers
    updateTimers(delta);
    
    // 2. Check conditions (stun, knockback, dead)
    if (dead || stunned || knockedBack) return;
    
    // 3. Special ability check (highest priority)
    if (hasSpecialAbility() && canUseSpecialAbility()) {
        useSpecialAbility(bombs);
        return;
    }
    
    // 4. Attack player check
    if (canAttack(playerPos)) {
        startAttack();
        return;
    }
    
    // 5. Chase target (player or bomb)
    chaseTarget(delta);
    
    // 6. Update animation state
    updateAnimationState();
}
```

#### 🎮 **Strategic Implications:**

**🥒 Cucumber Strategy:**
- **Player Counter:** Đặt bom xa Cucumber hoặc dùng chain reaction
- **Weakness:** Chậm khi thổi bom, có thể bị tấn công trong lúc thổi
- **Strength:** Phá hủy chiến thuật bom của player

**🏴‍☠️ BaldPirate Strategy:**
- **Player Counter:** Đặt bom làm mồi nhử, tấn công khi nó đuổi theo bom
- **Weakness:** Chậm hơn Cucumber, dễ bị đánh lừa
- **Strength:** Phân tán sự chú ý, tạo cơ hội cho enemies khác

**🐋 Whale Strategy:**
- **Player Counter:** Đặt nhiều bom cùng lúc, dùng bom làm shield
- **Weakness:** Chậm nhất, phạm vi nuốt nhỏ
- **Strength:** Xóa bom hoàn toàn, không thể reignite

**🔍 FollowAI Logic Code Chi Tiết:**

```java
// Core AI Logic trong FollowAI.update()
public boolean update(float delta, TileMap tileMap, Vector2 position, Rectangle bounds, Body body, boolean facingRight, float speed) {
    // 1. Timer Management
    if (jumpCd > 0f) jumpCd -= delta;
    
    // 2. Player Position Detection (400px range)
    float botCenterX = position.x + bounds.width * 0.5f;
    float dx = playerPos.x - botCenterX;
    float adx = Math.abs(dx);
    
    if (adx > DETECT_RANGE_PX) { // 400px detection range
        body.setLinearVelocity(0f, body.getLinearVelocity().y);
        return facingRight;
    }
    
    // 3. Stop Distance Logic (24px from player)
    float desiredVelPx = (adx <= STOP_DIST_PX) ? 0f : (dx > 0f ? speed : -speed);
    
    // 4. Obstacle Detection & Jump Logic
    boolean wallAhead = tileMap.isSolidAtPixel(probeX, feetY);
    boolean groundAhead = tileMap.isSolidAtPixel(groundProbeX, groundProbeY);
    
    if (wallAhead && jumpCd <= 0f && grounded) {
        body.setLinearVelocity(body.getLinearVelocity().x, JUMP_SPEED_MPS); // 5.0 m/s jump
        jumpCd = JUMP_COOLDOWN; // 0.25s cooldown
    }
    
    // 5. Physics Integration (64px = 1m conversion)
    float vxMps = desiredVelPx / PIXELS_PER_METER;
    body.setLinearVelocity(vxMps, body.getLinearVelocity().y);
}
```

#### Bomb System - Cơ chế chi tiết
**`Bomb.java`** - Hệ thống bom phức tạp với physics và chain reaction

**💣 Bomb States & Lifecycle:**
- **ON:** Trạng thái hoạt động, đếm ngược 3 giây
- **BOMB_BLOWN:** Bom bị thổi tắt (bởi Cucumber), không thể nổ
- **EXPLODING:** Đang nổ, áp dụng lực và damage
- **EXPLODED:** Đã nổ xong, chỉ hiển thị animation

**⏰ Timing & Physics:**
- **Countdown Timer:** 3.0 giây trước khi tự động nổ
- **Explosion Duration:** Animation nổ hoàn thành
- **Physics Body:** Dynamic body với initial velocity
- **Static Conversion:** Chuyển thành StaticBody khi nổ để dừng di chuyển

**💥 Explosion Mechanics:**
- **Damage Radius:** 96px bán kính gây damage
- **Visual Radius:** 128px animation explosion
- **Force Application:** 12.0f force để đẩy enemies
- **One-time Effect:** Chỉ áp dụng lực một lần khi chuyển sang EXPLODING

**🔗 Chain Reaction System:**
- **Trigger Condition:** Bom nổ kích hoạt bom khác trong bán kính
- **Chain Radius:** Sử dụng `explosionRadius` của bom đang nổ
- **Immediate Explosion:** Gọi `triggerImmediateExplosion()` cho bom gần
- **Distance Check:** Tính toán khoảng cách giữa tâm các bom

**🎯 Bomb Creation & Throwing:**
- **Constructor Options:**
  - `Bomb(x, y)` - Bom tĩnh
  - `Bomb(x, y, owner)` - Bom có owner
  - `Bomb(x, y, owner, world, velX, velY)` - Bom có velocity
- **Initial Velocity:** Có thể ném bom với lực ban đầu
- **Physics Integration:** Tạo Box2D body với velocity

**🎨 Animation System:**
- **Bomb ON:** 10 frames animation "Bomb On2"
- **Bomb OFF:** 1 frame animation "Bomb Off" (blown state)
- **Explosion:** 9 frames animation "Explotion"
- **Frame Duration:** 0.1s cho bomb, 0.05s cho explosion
- **Fallback System:** Tạo texture đơn giản nếu load thất bại

**🔄 Special States:**
- **Blown Bombs:** Không nổ, không di chuyển, có thể reignite
- **Reignition:** Bom blown có thể được kích nổ bởi explosion gần
- **Rolling Physics:** Bom có thể lăn trên ground với friction
- **Stop Detection:** Tự động dừng khi velocity thấp và trên ground

**🎵 Audio Integration:**
- **Boom Sound:** Phát `AudioManager.playBoomSound()` khi nổ
- **One-time Play:** Chỉ phát một lần khi chuyển sang EXPLODING state

#### Hệ thống tương tác - Cơ chế kết nối

**🔄 Player ↔ Bomb Interaction:**
- **Bomb Placement:** Player đặt bom với cooldown 0.7s
- **Bomb Charging:** Giữ nút để tăng lực ném (0.05 - 1.0 scale)
- **Chain Damage:** Player có thể bị damage từ bom của chính mình
- **Knockback Protection:** `knockbackLockSeconds` ngăn điều khiển khi bị đẩy

**🤖 AI ↔ Player Interaction:**
- **Detection System:** AI phát hiện player trong 400px radius
- **Pursuit Behavior:** AI di chuyển về phía player với stop distance 24px
- **Obstacle Navigation:** AI nhảy qua chướng ngại vật để theo đuổi
- **Attack Patterns:** AI tấn công player khi đủ gần

**💥 Bomb ↔ AI Interaction:**
- **Damage Application:** Bom nổ gây damage cho AI trong 96px radius
- **Physics Force:** Bom đẩy AI với lực 12.0f
- **Chain Reaction:** Bom AI có thể kích nổ bom khác
- **Blown State:** Một số AI có thể "thổi tắt" bom (Cucumber)

**🎮 Input ↔ Game Systems:**
- **Desktop Controls:** WASD + Space + X → Player actions
- **Mobile Controls:** Virtual joystick + touch buttons → Player actions
- **Bomb Charging:** Hold input → Visual feedback → Release → Throw force
- **Real-time Response:** Input được xử lý mỗi frame (60 FPS)

**🌍 Physics ↔ All Systems:**
- **Box2D Integration:** Tất cả objects đều có physics body
- **Collision Detection:** Pixel-perfect collision với tilemap
- **Force Application:** Bom, attacks, movement đều sử dụng physics
- **Realistic Movement:** Gravity, friction, momentum áp dụng cho tất cả

### 4. World & Physics

#### TileMap System
**`TileMap.java`**
- **Map Loading:** Hỗ trợ file TMX (Tiled Map Editor)
- **Layers:** Background, Foreground (collision), Objects
- **Tile Size:** 32x32 pixels (có thể thay đổi)
- **Spawn Points:** Tự động load vị trí spawn cho player và enemies
- **Collision Detection:** Pixel-perfect collision với tiles

#### Physics Engine
**`Box2DWorld.java`**
- Wrapper cho Box2D physics engine
- Quản lý:
  - Player body và movement
  - Enemy physics
  - Bomb explosions
  - Collision callbacks
- **Units:** 64 pixels = 1 meter (Box2D standard)

### 5. Graphics & Animation

#### Animation System
**`AnimationManager.java`** (172 dòng)
- Quản lý animations cho player
- **States:** IDLE, RUN, JUMP, FALL, HIT, DEAD
- Frame timing và loop control
- Texture region management

**`EnemyAnimationManager.java`**
- Animation system riêng cho enemies
- Hỗ trợ multiple enemy types
- State-based animation switching

#### Audio System
**`AudioManager.java`** (194 dòng)
- **Background Music:** 2 tracks (background.mp3, background2.mp3)
- **Sound Effects:** boom.wav, stun.mp3
- **Audio Toggle:** Có thể bật/tắt audio
- Volume control và loop management

### 6. Input & Controls

#### Joystick System
**`Joystick.java`** (217 dòng)
- Virtual joystick cho mobile controls
- **Features:**
  - Analog input với dead zone
  - Visual feedback
  - Touch area detection
  - Smooth movement input

#### Control Schemes
- **Desktop:** WASD/Arrow keys + Space (jump) + X (bomb)
- **Mobile:** Virtual joystick + touch buttons
- **Universal:** Mouse click support

### 7. UI System
- **Scene2D:** Sử dụng LibGDX Scene2D cho UI
- **Components:**
  - Pause button
  - Jump button (mobile)
  - Bomb button (mobile)
  - Audio toggle button
  - Virtual joystick
- **HUD:** Health bar, bomb count, score display

## Mô tả Gameplay

### Cơ chế điều khiển:
Người chơi dùng **joystick ảo** (vẽ ở góc trái dưới màn hình) để di chuyển nhân vật theo 4 hướng chính. Phía bên phải là **3 nút kỹ năng tấn công** gồm:

• **Jump Button**: Nút nhảy, cho phép nhân vật nhảy qua chướng ngại vật và platform với lực nhảy 220px.

• **Bomb Button**: Đặt bom tấn công, có hệ thống charging - giữ nút để tăng lực ném (0.8s để full charge), lực ném từ 100px/s đến 400px/s.

• **Explosion Skill**: Kỹ năng đặc biệt gây stun tất cả enemies trong phạm vi, có cooldown riêng biệt.

**Desktop Controls**: WASD/Arrow keys (di chuyển) + Space (nhảy) + X (đặt bom)

### Hệ thống đối tượng:

• **Player**: Nhân vật chính là cướp biển, có 100 HP, hoạt ảnh di chuyển mượt mà với các trạng thái IDLE/RUN/JUMP/FALL/HIT/DEAD. Có hệ thống knockback khi bị tấn công.

• **EnemyCucumber**: Kẻ địch cơ bản, tốc độ 180px/s, có kỹ năng **Bomb Blowing** - thổi tắt bom của player trong phạm vi 40px với cooldown 3s.

• **EnemyBaldPirate**: Kẻ địch trung bình, tốc độ 110px/s, có kỹ năng **Bomb Chasing** - ưu tiên đuổi theo bom thay vì player.

• **EnemyWhale**: Boss enemy mạnh nhất, 60 HP, tốc độ 90px/s, có kỹ năng **Bomb Swallowing** - nuốt bom của player trong phạm vi 50px với cooldown 5s.

• **Bomb**: Vũ khí chính, có 4 trạng thái ON/BOMB_BLOWN/EXPLODING/EXPLODED, nổ sau 3 giây, tạo chain reaction với bom khác trong bán kính.

### Cơ chế tính điểm:
Mỗi enemy bị tiêu diệt sẽ cộng thêm điểm. **Hệ thống thời gian hoàn thành** - thời gian hoàn thành mỗi level được lưu vào **Leaderboard** với top 5 kỷ lục nhanh nhất cho từng level. Khi thắng level, hiển thị thời gian hoàn thành và thông báo "NEW RECORD!" nếu đạt kỷ lục mới.

### Kết thúc trò chơi:
Khi thanh máu của nhân vật giảm về 0 hoặc rơi xuống kill zone (Y < -64px), trò chơi dừng lại và hiển thị màn hình **"Game Over"**. Người chơi có thể chọn **Play Again**, **Exit to Menu**, hoặc **Leaderboard**.

Khi hoàn thành level (tiêu diệt tất cả enemies), hiển thị màn hình **Victory** với thời gian hoàn thành, có các nút **Next Map**, **Leaderboard**, hoặc **Menu**.

## Game Features

### Core Gameplay
1. **Platforming:** Nhảy qua các platform và chướng ngại vật
2. **Combat:** Đặt bom để tiêu diệt enemies với chain reactions
3. **Exploration:** Khám phá 3 bản đồ khác nhau với độ khó tăng dần
4. **Survival:** Tránh enemies và giữ health, quản lý cooldown skills

### Advanced Features
1. **Bomb Charging:** Giữ nút bom để tăng sức mạnh
2. **Physics Simulation:** Realistic movement và collision
3. **AI Behaviors:** Enemies thông minh với pathfinding
4. **Multi-platform:** Hỗ trợ desktop và mobile
5. **Audio System:** Background music và sound effects

### Technical Features
1. **Box2D Integration:** Professional physics simulation
2. **Tiled Map Support:** Easy level design với Tiled Editor
3. **Animation System:** Smooth character animations
4. **Input Handling:** Multi-input support (keyboard, touch, mouse)
5. **Camera System:** Smooth camera following với bounds

## Asset Organization

### Sprites
- **Player:** Pirate character với multiple animation frames
- **Enemies:** Cucumber, BaldPirate, Whale với animations riêng
- **Environment:** Tiles, platforms, backgrounds
- **UI:** Buttons, icons, HUD elements

### Audio
- **Music:** 2 background tracks
- **SFX:** Explosion, jump, enemy sounds

### Maps
- **map_big_1.tmx, map_big_2.tmx, map_big_3.tmx:** 3 levels chính
- **temp/:** Temporary map files

## Build & Deployment

### Desktop (LWJGL3)
```bash
./gradlew lwjgl3:run
./gradlew lwjgl3:jar  # Tạo JAR file
```

### Android
```bash
./gradlew android:assembleDebug
./gradlew android:installDebug
```

### Development
```bash
./gradlew build        # Build tất cả
./gradlew clean        # Clean build files
./gradlew test         # Run tests
```

## Dependencies
- **LibGDX:** 1.12.1 (Core framework)
- **Box2D:** Physics engine
- **Scene2D:** UI system
- **Tiled:** Map loading support
- **LWJGL3:** Desktop platform
- **Android SDK:** Mobile platform

## Code Architecture

### Design Patterns
1. **Component System:** Modular enemy và player systems
2. **State Machine:** Animation và game state management
3. **Observer Pattern:** Event handling cho collisions
4. **Factory Pattern:** Enemy creation và management

### Performance Optimizations
1. **Object Pooling:** Bomb objects để tránh garbage collection
2. **Texture Atlases:** Efficient sprite rendering
3. **Culling:** Chỉ render objects trong camera view
4. **Physics Optimization:** Limited Box2D world size

## Future Enhancements
1. **Multiplayer:** Network gameplay
2. **More Levels:** Additional maps và challenges
3. **Power-ups:** Special items và abilities
4. **Save System:** Progress persistence
5. **Settings Menu:** Graphics và audio options

## FAQ - Câu hỏi thường gặp

### 🎮 Về Player System
**Q: Tại sao nhân vật không thể nhảy liên tiếp?**
A: Hệ thống có `canJump` flag và `isOnGround` check để tránh nhảy chồng chất. Chỉ nhảy được khi chạm đất.

**Q: Làm sao để thay đổi tốc độ di chuyển?**
A: Sửa `speed = 300f` trong Player.java. Giá trị này là pixel/second.

**Q: Tại sao có knockback lock?**
A: `knockbackLockSeconds` ngăn player điều khiển khi bị tấn công, tạo cảm giác realistic.

### 🤖 Về AI System
**Q: AI làm sao biết player ở đâu?**
A: AI sử dụng `playerPosRef` được inject từ GameScreen, kiểm tra trong phạm vi 400px.

**Q: Tại sao AI không rơi khỏi platform?**
A: AI có ground detection system, kiểm tra 3 điểm phía trước trước khi di chuyển.

**Q: AI nhảy như thế nào?**
A: AI nhảy với tốc độ 5.0 m/s khi gặp tường, có cooldown 0.25s giữa các lần nhảy.

### 💣 Về Bomb System
**Q: Bom nổ sau bao lâu?**
A: 3 giây countdown timer, có thể kích nổ ngay lập tức bằng chain reaction.

**Q: Làm sao tạo chain reaction?**
A: Bom nổ kiểm tra tất cả bom khác trong bán kính, gọi `triggerImmediateExplosion()`.

**Q: Bom blown là gì?**
A: Bom bị thổi tắt bởi Cucumber enemy, không thể nổ nhưng có thể reignite.

### 🌍 Về Physics
**Q: Tại sao dùng Box2D?**
A: Box2D cung cấp realistic physics, collision detection, và force application.

**Q: Tỷ lệ pixel/meter là gì?**
A: 64 pixel = 1 meter, đây là standard của Box2D để có physics chính xác.

**Q: Làm sao tạo knockback effect?**
A: Sử dụng `applyImpulse()` hoặc `applyForce()` với vector direction.

### 🎨 Về Animation
**Q: Animation states hoạt động như thế nào?**
A: State machine kiểm tra `velocity`, `isOnGround`, `health` để chuyển đổi states.

**Q: Tại sao có nhiều animation managers?**
A: Player và Enemy có animation systems riêng biệt với sprite sets khác nhau.

### 🔧 Về Performance
**Q: Làm sao optimize game?**
A: Object pooling cho bombs, culling cho rendering, limited Box2D world size.

**Q: Tại sao dùng Scene2D cho UI?**
A: Scene2D cung cấp efficient UI rendering, input handling, và layout management.

---

*Documentation được tạo tự động dựa trên source code analysis*

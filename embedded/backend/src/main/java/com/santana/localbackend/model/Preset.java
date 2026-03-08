package com.santana.localbackend.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "preset")
public class Preset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(name = "string_e2", nullable = false)
    private BigDecimal stringE2;
    @Column(name = "string_a", nullable = false)
    private BigDecimal stringA;
    @Column(name = "string_d", nullable = false)
    private BigDecimal stringD;
    @Column(name = "string_g", nullable = false)
    private BigDecimal stringG;
    @Column(name = "string_b", nullable = false)
    private BigDecimal stringB;
    @Column(name = "string_e4", nullable = false)
    private BigDecimal stringE4;

    public Long getId() { return id; }
    public String getName() { return name; }
    public BigDecimal getStringE2() { return stringE2; }
    public BigDecimal getStringA() { return stringA; }
    public BigDecimal getStringD() { return stringD; }
    public BigDecimal getStringG() { return stringG; }
    public BigDecimal getStringB() { return stringB; }
    public BigDecimal getStringE4() { return stringE4; }

    public void setId(Long id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setStringE2(BigDecimal v) { this.stringE2 = v; }
    public void setStringA(BigDecimal v) { this.stringA = v; }
    public void setStringD(BigDecimal v) { this.stringD = v; }
    public void setStringG(BigDecimal v) { this.stringG = v; }
    public void setStringB(BigDecimal v) { this.stringB = v; }
    public void setStringE4(BigDecimal v) { this.stringE4 = v; }
}

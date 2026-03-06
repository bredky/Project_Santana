package com.santana.remote.model;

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

    @Column(nullable = false)
    private BigDecimal stringE2;
    @Column(nullable = false)
    private BigDecimal stringA;
    @Column(nullable = false)
    private BigDecimal stringD;
    @Column(nullable = false)
    private BigDecimal stringG;
    @Column(nullable = false)
    private BigDecimal stringB;
    @Column(nullable = false)
    private BigDecimal stringE4;

    public Long getId() {
        return id;
    }
    public String getName() {
        return name;
    }

    public BigDecimal getString_e2() { return string_e2; }
    public BigDecimal getString_a() { return string_a; }
    public BigDecimal getString_d() { return string_d; }
    public BigDecimal getString_g() { return string_g; }
    public BigDecimal getString_b() { return string_b; }
    public BigDecimal getString_e4() { return string_e4; }

    public void setId(Long id) { 
        this.id = id; 
    }
    public void setName(String name) { 
        this.name = name; 
    }

    public void setString_e2(BigDecimal v) { this.string_e2 = v; }
    public void setString_a(BigDecimal v) { this.string_a = v; }
    public void setString_d(BigDecimal v) { this.string_d = v; }
    public void setString_g(BigDecimal v) { this.string_g = v; }
    public void setString_b(BigDecimal v) { this.string_b = v; }
    public void setString_e4(BigDecimal v) { this.string_e4 = v; }
}
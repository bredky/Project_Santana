package com.santana.localbackend.model;

import jakarta.persistence.*;
import java.math.BigDecimal;


/**
 * The Preset Class holds data the defines a tuning for a guitar.  It holds the names and
 * frequencies for the notes for the six strings, as well as a name/id for the tuning style
 */
@Entity
@Table(name = "preset")
public class Preset {

    //The numerical id in the database
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //the name of the tuning style, eg: "E Standard"
    @Column(nullable = false, unique = true)
    private String name;

    //Hertz frequency for each string
    @Column(name = "string_5", nullable = false)
    private BigDecimal string5;
    @Column(name = "string_4", nullable = false)
    private BigDecimal string4;
    @Column(name = "string_3", nullable = false)
    private BigDecimal string3;
    @Column(name = "string_2", nullable = false)
    private BigDecimal string2;
    @Column(name = "string_1", nullable = false)
    private BigDecimal string1;
    @Column(name = "string_0", nullable = false)
    private BigDecimal string0;

    /**
     * getter for preset id #
     * @return long id
     */
    public Long getId() { return id; }
    /**
     * getter for tuning name
     * @return Stringname
     */
    public String getName() { return name; }
    /**
     * Getters for the the frequency of each note
     * @return BigDecimal representation of hertz
     */
    public BigDecimal getString5() { return string5; }    
    public BigDecimal getString4() { return string4; }
    public BigDecimal getString3() { return string3; }
    public BigDecimal getString2() { return string2; }
    public BigDecimal getString1() { return string1; }
    public BigDecimal getString0() { return string0; }

    /**
     * set the id of the created preset
     * @param id Long number for id
     */
    public void setId(Long id) { this.id = id; }
    /**
     * change the name of a tuning 
     * @param name String name of tuning style
     */
    public void setName(String name) { this.name = name; }
    /**
     * Setters for the nutes in a tuning
     * @param v BiGDecimal number to represent the hertz frequency
     */
    public void setString5(BigDecimal v) { this.string5 = v; }
    public void setString4(BigDecimal v) { this.string4 = v; }
    public void setString3(BigDecimal v) { this.string3 = v; }
    public void setString2(BigDecimal v) { this.string2 = v; }
    public void setString1(BigDecimal v) { this.string1 = v; }
    public void setString0(BigDecimal v) { this.string0 = v; }
}
